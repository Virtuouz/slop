package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.net.EndMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.core.api.combat.Held;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiPredicate;
import net.minecraft.server.level.ServerPlayer;

/**
 * What players' games say about their own moves. Each message counts once and in order, only so
 * many are read, and only from who may act. What gets through goes to the engine.
 */
public final class Inbox {
    /** More messages than this within a second are dropped unread. */
    static final int MOST = 40;

    private static final int SECOND = 20;

    private static final class Box {
        // The number that came last, and the one that was dealt with last.
        int came;
        int answered;
        // The action that this player's game heard of last.
        int action;
        long since;
        int read;
    }

    private static final Map<UUID, Box> BOXES = new HashMap<>();

    private Inbox() {}

    /** Returns whether the engine took it, or will be given it in a moment. */
    public static boolean read(ServerPlayer player, InputMessage message) {
        return read(player, message, PlayerMoves::input);
    }

    static boolean read(
            ServerPlayer player,
            InputMessage message,
            BiPredicate<ServerPlayer, InputMessage> engine) {
        Box box = BOXES.computeIfAbsent(player.getUUID(), id -> new Box());
        long now = player.server.getTickCount();
        if (now - box.since >= SECOND) {
            box.since = now;
            box.read = 0;
        }
        if (++box.read > MOST || message.number() <= box.came) {
            return false;
        }
        // Whatever comes of it, this number is spent. A gap means only that a message is missing.
        box.came = message.number();
        player.resetLastActionTime();
        return Walk.waits(player, () -> act(player, box, message, engine))
                || act(player, box, message, engine);
    }

    private static boolean act(
            ServerPlayer player,
            Box box,
            InputMessage message,
            BiPredicate<ServerPlayer, InputMessage> engine) {
        box.answered = message.number();
        if (message.held() >= 0
                && message.held() <= 8
                && mayAct(player)
                && engine.test(player, message)) {
            return true;
        }
        if (message.kind() != InputMessage.Kind.RELEASE) {
            // Their game may have begun the next action by itself.
            Sync.send(
                    player,
                    new EndMessage(player.getId(), box.answered, box.action + 1, End.REFUSED));
        }
        return false;
    }

    private static boolean mayAct(ServerPlayer player) {
        return player.isAlive()
                && !player.isRemoved()
                && !player.isSpectator()
                && !player.isSleeping()
                && !Held.is(player);
    }

    /** The number of the player's last message that was dealt with. */
    static int answered(ServerPlayer player) {
        Box box = BOXES.get(player.getUUID());
        return box == null ? 0 : box.answered;
    }

    static void acted(ServerPlayer player, int action) {
        BOXES.computeIfAbsent(player.getUUID(), id -> new Box()).action = action;
    }

    static void forget(UUID player) {
        BOXES.remove(player);
    }

    static void clear() {
        BOXES.clear();
    }
}
