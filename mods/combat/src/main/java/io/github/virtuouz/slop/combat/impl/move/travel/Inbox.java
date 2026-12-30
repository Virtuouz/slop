package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Kind;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply.Command;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply.Result;
import io.github.virtuouz.slop.combat.impl.move.net.EndMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.core.api.combat.Held;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;

/**
 * What players' games say about their own moves. Each message counts once and in order, only so
 * many are read, and only from who may act. What gets through goes to the engine.
 */
public final class Inbox {
    /** More messages than this within a second are dropped unread. */
    static final int MOST = 40;

    private static final int SECOND = 20;

    /** Stamped before Walk can defer a command. Only outstanding receipts take space. */
    public record Receipt(
            long sequence,
            Command command,
            int number,
            int skip,
            long received,
            long generation,
            long equipment,
            int steering,
            int slot,
            float yaw,
            float pitch) {}

    static final class Box {
        int came;
        int action;
        long since;
        int read;
        long sequence;
        Receipt dispatching;
        boolean retained;
        String refusal;
        final TreeMap<Long, Receipt> pending = new TreeMap<>();
        final TreeSet<Integer> graph = new TreeSet<>();

        long acknowledged() {
            return pending.isEmpty() ? sequence : pending.firstKey() - 1;
        }

        int answered() {
            return graph.isEmpty() ? came : graph.first() - 1;
        }

        int graphAck() {
            for (Receipt command : pending.values()) {
                switch (command.command) {
                    case PRESS, RELEASE, HOLD, ABILITY, STEER -> {
                        return command.number - 1;
                    }
                    default -> {}
                }
            }
            return came;
        }

        Receipt receive(
                ServerPlayer player,
                Sync.Life life,
                Command command,
                int number,
                int skip,
                int steering,
                int slot) {
            Receipt receipt =
                    new Receipt(
                            ++sequence,
                            command,
                            number,
                            skip,
                            player.server.getTickCount(),
                            life.generation,
                            life.equipment,
                            steering,
                            slot,
                            player.getYRot(),
                            player.getXRot());
            pending.put(sequence, receipt);
            if (Live.on())
                Live.server(player, life.header())
                        .input(
                                Kind.RECEIVE,
                                sequence,
                                new TraceEvent.Input(
                                        Live.name(command),
                                        steering,
                                        slot,
                                        receipt.received,
                                        -1,
                                        -1,
                                        acknowledged(),
                                        false,
                                        false,
                                        number,
                                        "",
                                        Live.context(player)),
                                "");
            return receipt;
        }

        void cancel(ServerPlayer player, Sync.Life life) {
            for (Receipt receipt : List.copyOf(pending.values())) {
                if (receipt == dispatching) continue;
                graph.remove(receipt.number);
                finish(player, life, receipt, Result.STALE);
            }
        }

        void finish(ServerPlayer player, Sync.Life life, Receipt receipt, Result result) {
            if (!pending.remove(receipt.sequence, receipt)) return;
            var reply =
                    new CommandReply(
                            life.header(),
                            receipt.sequence,
                            receipt.command,
                            receipt.number,
                            receipt.skip,
                            receipt.received,
                            player.server.getTickCount(),
                            receipt.generation,
                            receipt.equipment,
                            receipt.steering,
                            receipt.slot,
                            receipt.yaw,
                            receipt.pitch,
                            result,
                            reason(receipt, result));
            if (Live.on()) Live.server(player, reply.header()).reply(reply);
            Sync.send(player, reply);
        }

        private String reason(Receipt receipt, Result result) {
            if (result != Result.REFUSED) return result.name().toLowerCase(Locale.ROOT);
            if (receipt == dispatching && refusal != null) return refusal;
            return fallback(receipt.command);
        }
    }

    private Inbox() {}

    private static String fallback(Command command) {
        return switch (command) {
            case PRESS, RELEASE, HOLD, ABILITY -> "no_link";
            case SWING -> "swing_ineligible";
            case WIND_UP, LOWER -> "hold_ineligible";
            case GUARD_UP, GUARD_DOWN -> "guard_ineligible";
            case ROLL -> "roll_ineligible";
            case HITS -> "invalid_report";
            case AIM, SWAP, STEER -> "ignored";
        };
    }

    /** Annotate only the command being dispatched, even when dispatch nests. */
    public static boolean refuse(ServerPlayer player, String reason) {
        Box box = Sync.life(player).box;
        if (box.dispatching != null) box.refusal = reason;
        return false;
    }

    /** A v2 policy can retain the current command until its actual decision at yield. */
    public static Receipt retain(ServerPlayer player) {
        Box box = Sync.life(player).box;
        if (box.dispatching == null) throw new IllegalStateException("No command being dispatched");
        box.retained = true;
        return box.dispatching;
    }

    /** Check before committing a deferred decision. An interruption already answered stale work. */
    public static boolean current(ServerPlayer player, Receipt receipt) {
        Sync.Life life = Sync.observe(player);
        return life.box.pending.get(receipt.sequence) == receipt
                && receipt.generation == life.generation;
    }

    public static void complete(ServerPlayer player, Receipt receipt, Result result) {
        if (current(player, receipt)) {
            Sync.Life life = Sync.life(player);
            life.box.finish(player, life, receipt, result);
        }
    }

    /** Preserve immediate dispatch and the original channel's own checks for v1. */
    public static void immediate(
            ServerPlayer player,
            Command command,
            int number,
            int steering,
            BooleanSupplier dispatch) {
        Sync.Life life = Sync.observe(player);
        Box box = life.box;
        Receipt receipt = box.receive(player, life, command, number, 0, steering, 0);
        dispatch(player, life, receipt, dispatch);
    }

    private static boolean dispatch(
            ServerPlayer player, Sync.Life life, Receipt receipt, BooleanSupplier apply) {
        Box box = life.box;
        Receipt outer = box.dispatching;
        boolean retained = box.retained;
        String refusal = box.refusal;
        box.refusal = null;
        box.dispatching = receipt;
        box.retained = false;
        try {
            boolean accepted = apply.getAsBoolean();
            if (accepted) {
                if (receipt.command == Command.WIND_UP) life.holding = true;
                if (receipt.command == Command.LOWER) life.holding = false;
            }
            if (box.retained && receipt.generation != life.generation) {
                box.finish(player, life, receipt, Result.STALE);
            } else if (!accepted || !box.retained) {
                box.finish(player, life, receipt, accepted ? Result.ACCEPTED : Result.REFUSED);
            }
            return accepted;
        } finally {
            box.refusal = refusal;
            box.dispatching = outer;
            box.retained = retained;
        }
    }

    /** Returns whether the engine took it, or will be given it in a moment. */
    public static boolean read(ServerPlayer player, InputMessage message) {
        return read(player, message, PlayerMoves::input);
    }

    static boolean read(
            ServerPlayer player,
            InputMessage message,
            BiPredicate<ServerPlayer, InputMessage> engine) {
        return read(player, message, engine, work -> Walk.waits(player, work));
    }

    static boolean read(
            ServerPlayer player,
            InputMessage message,
            BiPredicate<ServerPlayer, InputMessage> engine,
            Predicate<Runnable> defer) {
        Sync.Life life = Sync.life(player);
        Box box = life.box;
        long now = player.server.getTickCount();
        if (now - box.since >= SECOND) {
            box.since = now;
            box.read = 0;
        }
        if (++box.read > MOST
                || message.number() <= box.came
                || life.trial() && box.pending.size() >= 64) {
            return false;
        }
        Sync.observe(player);
        int skip = message.number() == box.came + 1 ? 0 : box.came + 1;
        box.came = message.number();
        box.graph.add(box.came);
        Receipt receipt =
                box.receive(
                        player,
                        life,
                        Command.valueOf(message.kind().name()),
                        box.came,
                        skip,
                        message.held(),
                        message.slot());
        player.resetLastActionTime();
        return defer.test(() -> act(player, life, receipt, message, engine))
                || act(player, life, receipt, message, engine);
    }

    private static boolean act(
            ServerPlayer player,
            Sync.Life life,
            Receipt receipt,
            InputMessage message,
            BiPredicate<ServerPlayer, InputMessage> engine) {
        Box box = life.box;
        if (box.pending.get(receipt.sequence) != receipt) return false;
        Sync.Life current = Sync.observe(player);
        if (!box.graph.remove(receipt.number)) return false;
        boolean stale =
                current != life
                        || receipt.generation != life.generation
                        || life.trial() && receipt.equipment != life.equipment;
        if (stale) {
            box.finish(player, life, receipt, Result.STALE);
            return false;
        }
        boolean accepted =
                dispatch(
                        player,
                        life,
                        receipt,
                        () ->
                                message.held() < 0 || message.held() > 8
                                        ? refuse(player, "invalid_steering")
                                        : !mayAct(player)
                                                ? refuse(player, "inactive")
                                                : engine.test(player, message));
        if (!accepted && Sync.life(player) == life) {
            Sync.send(
                    player,
                    new EndMessage(player.getId(), message.number(), box.action + 1, End.REFUSED));
        }
        return accepted;
    }

    private static boolean mayAct(ServerPlayer player) {
        return player.isAlive()
                && !player.isRemoved()
                && !player.isSpectator()
                && !player.isSleeping()
                && !Held.is(player);
    }

    /** Contiguous graph acknowledgment, including missing numbers that were explicitly skipped. */
    static int answered(ServerPlayer player) {
        return Sync.life(player).box.answered();
    }

    static void acted(ServerPlayer player, int action) {
        Sync.life(player).box.action = action;
    }
}
