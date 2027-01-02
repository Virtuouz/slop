package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.AttackKey;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.combat.impl.Combos;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.ShieldRules;
import io.github.virtuouz.slop.combat.impl.Staminas;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.dual.Grip;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Beat;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply.Result;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.Crowd;
import io.github.virtuouz.slop.combat.impl.move.travel.HammerStep;
import io.github.virtuouz.slop.combat.impl.move.travel.Inbox;
import io.github.virtuouz.slop.combat.impl.move.travel.Live;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import io.github.virtuouz.slop.combat.impl.move.travel.Walk;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.mixin.LivingEntityAccessor;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import org.jetbrains.annotations.Nullable;

/**
 * From a player's keys to moves, on the server. A tap is a light press, holding the key a heavy
 * one; without a heavy move the press itself counts. Everything else, such as what a move is worth
 * or how long it keeps the player busy, is asked here too.
 */
public final class PlayerMoves {
    /**
     * A press may come so many ticks too early, for an uneven line. It is only kept until its turn
     * comes, so nothing begins any sooner for it.
     */
    private static final double EARLY = 3;

    /** So many ticks after a roll the next move still begins out of it. */
    public static final int AFTER_ROLL = 10;

    /** The same for a perfect block. The guard has to go down first, so it is longer. */
    public static final int AFTER_BLOCK = 15;

    static final double EPSILON = 1.0E-6;
    static final double NEVER = -1.0E9;

    private static final Map<UUID, State> PLAYERS = new HashMap<>();

    private PlayerMoves() {}

    /**
     * What an action of a player is.
     *
     * @param weapon the moveset it belongs to, or the pair's ID
     * @param click its place in the combo, from 1
     * @param factor what full combos had earned as it began, as a factor on its damage
     */
    public record Doing(
            ResourceLocation weapon,
            Optional<DualWielding.Pair> pair,
            boolean heavy,
            int click,
            double factor) {}

    private record Press(
            long at, Steering held, Grip grip, double deadline, WeaponRule.Choice choice) {}

    record Wanted(
            Graph.Input input,
            Steering held,
            Grip grip,
            Rules.Order order,
            WeaponRule.Branch branch) {
        Wanted(Graph.Input input, Steering held, Grip grip, Rules.Order order) {
            this(input, held, grip, order, null);
        }
    }

    static final class State {
        final java.util.Map<ResourceLocation, Long> ready = new java.util.HashMap<>();
        ServerPlayer player;
        Rules.Movement movement;
        // The key is down, and it isn't settled yet whether it is a tap.
        @Nullable Press press;
        boolean hold;
        double phase;
        double release = Double.POSITIVE_INFINITY;
        boolean cutting;
        // Settled, and waiting for its turn.
        @Nullable Wanted wanted;
        // The move that runs, if one does, and the press that counted for what comes after it.
        @Nullable Body body;
        @Nullable Wanted counted;
        // The last move, for the moment in which a press still goes on from it.
        @Nullable Body ended;
        @Nullable Run last;
        int action;
        // The running action and the one before: in one tick one can strike and the next begin.
        final Map<Integer, Doing> doing = new HashMap<>();
        // A weapon that was put away in the middle of a move still has to run out.
        double lockedUntil = NEVER;
        double guardUntil = NEVER;
        double rollUsed = NEVER;
        double blockedAt = NEVER;
        // An ability's press that waits for its turn, and the ability whose move runs.
        @Nullable Weaving.Kept ability;
        @Nullable Weaving.Running woven;
        // When a press counts that goes on from the node an ability handed back, or not a number.
        double linkAt = Double.NaN;

        @Nullable Inbox.Receipt down;
        @Nullable Inbox.Receipt pending;
        boolean rolling;
        boolean profiled;
        boolean pinned;

        void answerDown(Result result) {
            if (down != null) {
                Inbox.complete(player, down, result);
                down = null;
            }
        }

        void answer(Result result) {
            answerDown(result);
            if (pending != null) {
                Inbox.complete(player, pending, result);
                pending = null;
            }
        }

        void forgetKeys() {
            answer(Result.CANCELED);
            release = Double.POSITIVE_INFINITY;
            press = null;
            hold = false;
            wanted = null;
            Weaving.cancel(this, Result.CANCELED);
        }

        void forgetLast() {
            if (ended != null) {
                Combos.over(ended.player, ended.phrase, false);
            }
            ended = null;
            last = null;
        }
    }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            if (victim instanceof ServerPlayer player
                    && !blocked
                    && taken > 0
                    && source.getEntity() instanceof LivingEntity enemy
                    && enemy != player) {
                State state = PLAYERS.get(player.getUUID());
                if (state != null && state.body != null && state.body.facts != null) {
                    Recovery.current(player).ifPresent(p -> state.body.facts.record(p.struck));
                }
            }
        });
        Presses.provide((player, run) -> run.plan().profile());
        CombatSignals.BLOCK.register(
                (defender, source, prevented) -> blocked(source.getEntity(), false));
        ServerTickEvents.END_SERVER_TICK.register(
                server -> server.getPlayerList().getPlayers().forEach(PlayerMoves::tick));
        CombatSignals.PERFECT_BLOCK.register((defender, source, prevented) -> {
            blocked(source.getEntity(), true);
            if (defender instanceof ServerPlayer player && !GuardReply.pending(player)) {
                state(player).blockedAt = now(player);
            }
        });
        // This may come on the network's thread, and stopping a move changes the player.
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                server.execute(() -> {
                    Engine.stop(handler.player);
                    // Whoever is back already has a body of their own, and keeps what it began.
                    ServerPlayer back = server.getPlayerList().getPlayer(handler.player.getUUID());
                    if (back == null || back == handler.player) {
                        PLAYERS.remove(handler.player.getUUID());
                    }
                }));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PLAYERS.clear();
        });
    }

    private static void blocked(@Nullable Entity attacker, boolean perfect) {
        if (!(attacker instanceof ServerPlayer player) || PlayerStrikes.now(player) == null) return;
        State state = PLAYERS.get(player.getUUID());
        if (state != null && state.body != null && state.body.facts != null) {
            state.body.facts.record(Profile.Condition.BLOCKED);
            if (perfect) state.body.facts.record(Profile.Condition.PERFECT);
        }
    }

    private static Run source(ServerPlayer player, State state) {
        Run run = Engine.of(player).orElse(state.last);
        if (run == null || !Rules.trial(run)) return null;
        if (run == state.last
                && (now(player) > Rules.expires(run) || !state.ended.grip.holds(player))) {
            state.forgetLast();
            return null;
        }
        return run;
    }

    static State state(ServerPlayer player) {
        State state = PLAYERS.computeIfAbsent(player.getUUID(), id -> new State());
        if (state.player != player) {
            // Somebody new, or the same one after death. The number of the action goes on.
            state.ready.clear();
            state.player = player;
            state.movement = new Rules.Movement(player);
            state.forgetKeys();
            state.forgetLast();
        }
        return state;
    }

    @Nullable
    public static Rules.Movement movement(ServerPlayer player) {
        var state = PLAYERS.get(player.getUUID());
        return state != null && state.player == player ? state.movement : null;
    }

    static long now(ServerPlayer player) {
        return player.server.getTickCount();
    }

    /**
     * A player's game sent something. Its number was already checked.
     *
     * @return whether it was taken
     */
    public static boolean input(ServerPlayer player, InputMessage message) {
        State state = state(player);
        checkPending(player, state);
        return switch (message.kind()) {
            case STEER -> {
                if (message.slot() >= InputMessage.SHIELD_ATTACK
                        && message.slot() <= InputMessage.SHIELD_DROP)
                    yield Blocks.attack(
                            player,
                            Steering.of(message.held()),
                            message.slot() == InputMessage.SHIELD_SPRINT,
                            message.slot() == InputMessage.SHIELD_DROP);
                if (message.slot() == 0 && ShieldRules.braced(player)) {
                    Blocks.steer(player, Steering.of(message.held()));
                    yield true;
                }
                var steering = source(player, state);
                if (steering == null && !Rolls.isRolling(player)
                        || message.slot() != 0
                                && (message.slot() != 1
                                        || steering == null
                                        || steering.dodge() == null)) yield false;
                state.cutting = message.slot() == 1;
                state.movement.steer(Steering.of(message.held()));
                HammerStep.steer(player, Steering.of(message.held()));
                yield true;
            }
            case PRESS -> {
                Run current = Engine.of(player).orElse(null);
                boolean early = current != null && now(player) < Rules.open(current);
                boolean accepted = press(player, state, Steering.of(message.held()));
                WeaponRule.held(player)
                        .pressed(
                                player,
                                current,
                                !accepted
                                        ? WeaponRule.PressResult.DISCARDED
                                        : early
                                                ? WeaponRule.PressResult.BUFFERED
                                                : WeaponRule.PressResult.ACCEPTED);
                yield accepted;
            }
            case RELEASE ->
                    message.slot() != 0
                            ? release(player, state, message)
                            : state.press == null || state.hold && state.profiled
                                    ? Inbox.refuse(player, "no_press")
                                    : settle(player, state, Graph.Input.LIGHT);
            case HOLD -> {
                if (state.press == null || state.hold) {
                    yield Inbox.refuse(player, "no_press");
                }
                if (state.profiled && state.pending == null && source(player, state) != null)
                    state.pending = Inbox.retain(player);
                state.hold = true;
                state.phase = message.fraction();
                yield !due(player, state) || settle(player, state, Graph.Input.HEAVY);
            }
            case ABILITY ->
                    message.slot() >= 2 && ShieldRules.equipped(player)
                            ? Blocks.skill(player, message.slot())
                            : Weaving.press(player, state, message);
        };
    }

    private static boolean release(ServerPlayer player, State state, InputMessage message) {
        Run active = Engine.of(player).orElse(null);
        boolean charging = active != null && active.charge() != null;
        // Packets can bunch up before the server's hold threshold or a buffered exit.
        boolean pending =
                state.hold
                        || state.counted != null && state.counted.input == Graph.Input.HEAVY
                        || state.wanted != null && state.wanted.input == Graph.Input.HEAVY;
        if ((!charging && (!pending || !Weapon.charges(player))) || Double.isFinite(state.release))
            return Inbox.refuse(player, "no_press");
        if (message.slot() == -1) {
            state.forgetKeys();
            state.counted = null;
            if (charging) Engine.stop(player);
            return true;
        }
        if (message.slot() < 1) return false;
        state.release = now(player) + message.fraction();
        return true;
    }

    private static void checkPending(ServerPlayer player, State state) {
        if (state.down != null && !Inbox.current(player, state.down)
                || state.pending != null && !Inbox.current(player, state.pending)) {
            state.forgetKeys();
            state.counted = null;
        }
        if (state.press != null && now(player) > state.press.deadline) {
            state.answer(Result.EXPIRED);
            state.press = null;
            state.hold = false;
        }
    }

    private static boolean press(ServerPlayer player, State state, Steering held) {
        Weapon weapon = Weapon.of(player).orElse(null);
        Run from = source(player, state);
        boolean trial =
                from != null
                        || weapon != null
                                && MoveData.declared(
                                        player.registryAccess(), weapon.moves().light());
        Run active = Engine.of(player).orElse(null);
        if (active != null
                && (state.press != null || state.wanted != null || state.counted != null)
                && weapon != null
                && state.body != null
                && state.body.grip.holds(player)
                && state.ability == null
                && !state.rolling
                && may(player)
                && Presses.early(active, now(player), weapon)) {
            state.answer(Result.CANCELED);
            state.press = null;
            state.counted = null;
            state.wanted = null;
            Engine.unpress(player);
        }
        if (state.press != null
                && state.press.grip.holds(player)
                && (trial
                        || state.profiled
                        || Engine.of(player)
                                .filter(r -> Presses.profile(player, r).rules().isPresent())
                                .isPresent())) return Inbox.refuse(player, "ignored");
        if (state.press != null) state.answer(Result.CANCELED);
        state.press = null;
        state.hold = false;
        state.profiled = trial;
        if (weapon == null) return Inbox.refuse(player, "no_weapon");
        if (!may(player)) return Inbox.refuse(player, recovering(player) ? "recovery" : "busy");
        if (!counts(player, state, weapon))
            return Inbox.refuse(
                    player,
                    state.counted != null || state.wanted != null || state.ability != null
                            ? "ignored"
                            : "outside_window");
        state.release = Double.POSITIVE_INFINITY;
        player.resetLastActionTime();
        double deadline = Double.POSITIVE_INFINITY;
        if (from != null) {
            if (state.rolling
                    || !Presses.accepts(
                            from.plan().profile(),
                            from,
                            now(player),
                            weapon.moves().heavy().isPresent(),
                            Presses.buffer(weapon, from)))
                return Inbox.refuse(player, "outside_window");
            deadline = Rules.attackDeadline(from, now(player), Presses.buffer(weapon, from));
        } else if (trial) {
            // The key can disappear without an up (screen or unfunded hold).
            deadline = now(player) + CombatConfig.get().holdTicks() + EARLY;
        }
        if (trial) {
            state.movement.steer(held);
            HammerStep.steer(player, held);
        }
        if (trial && weapon.moves().heavy().isPresent()) state.down = Inbox.retain(player);
        state.press =
                new Press(
                        now(player),
                        held,
                        Grip.of(player, weapon.pair().isPresent()),
                        deadline,
                        WeaponRule.held(player).choose(player, active, held));
        return weapon.moves().heavy().isPresent() || settle(player, state, Graph.Input.LIGHT);
    }

    static boolean may(ServerPlayer player) {
        if (io.github.virtuouz.slop.combat.impl.weapon.Wounds.recovering(player)) return false;
        return !Engine.replying(player)
                && !recovering(player)
                && Swings.canFight(player)
                && !player.isUsingItem()
                && !Blocks.isUp(player)
                && player.getMainHandItem().isItemEnabled(player.serverLevel().enabledFeatures());
    }

    /** One in the middle of something does nothing, and only the first one near its end counts. */
    private static boolean counts(ServerPlayer player, State state, Weapon weapon) {
        double soon = now(player) + EARLY + EPSILON;
        if (state.wanted != null
                || state.counted != null
                || state.ability != null
                || soon + AttackKey.GRACE < Rolls.endsAt(player)
                        && Engine.of(player).filter(r -> r.dodge() != null).isEmpty()) {
            return false;
        }
        Run run = Engine.of(player).orElse(null);
        // A changed grip means this press is the next weapon's.
        if (run == null || state.body == null || !state.body.grip.holds(player)) return true;
        if (!state.body.weapon.id().equals(weapon.id())) return false;
        var profile = Rules.trial(run) ? run.plan().profile() : Presses.profile(player, run);
        double buffer = Presses.buffer(weapon, run);
        return profile.rules().isEmpty()
                ? now(player) + buffer + EPSILON >= Rules.open(run)
                : Presses.accepts(
                        profile, run, now(player), weapon.moves().heavy().isPresent(), buffer);
    }

    /** Whether the key was down long enough. The player's game counts the press's own tick too. */
    private static boolean due(ServerPlayer player, State state) {
        return now(player) >= state.press.at + CombatConfig.get().holdTicks() - 1;
    }

    private static boolean settle(ServerPlayer player, State state, Graph.Input input) {
        Press press = state.press;
        state.press = null;
        state.hold = false;
        if (!press.grip.holds(player) || now(player) > press.deadline) {
            state.answer(Result.EXPIRED);
            return Inbox.refuse(player, "expired");
        }
        var branch =
                press.choice == null
                        ? null
                        : input == Graph.Input.LIGHT ? press.choice.tap() : press.choice.hold();
        if (branch != null) {
            if (state.ready.getOrDefault(branch.move(), 0L) > now(player)) {
                state.answer(Result.REFUSED);
                return false;
            }
            if (branch.main()) input = Graph.Input.LIGHT;
        }
        Rules.Order order = Rules.Order.attack(input, press.held, press.at, now(player));
        Run from = source(player, state);
        if (from != null)
            order =
                    order.capture(player, state.movement, from)
                            .buffered(from, Presses.buffer(player, from));
        if (from != null && !Double.isFinite(order.due(from))) {
            state.answer(Result.REFUSED);
            return false;
        }
        state.answerDown(Result.ACCEPTED);
        if (from != null && state.pending == null) state.pending = Inbox.retain(player);
        state.wanted = new Wanted(input, press.held, press.grip, order, branch);
        boolean accepted = go(player, state);
        if (!accepted) state.answer(Result.REFUSED);
        return accepted;
    }

    /** Gives what is wanted to the running move, or begins one. False if nothing comes of it. */
    private static boolean go(ServerPlayer player, State state) {
        Wanted wanted = state.wanted;
        Weapon weapon = Weapon.of(player).orElse(null);
        if (weapon == null
                || !wanted.grip.holds(player)
                || !may(player)
                || weapon.move(wanted.input).isEmpty()) {
            state.wanted = null;
            return Inbox.refuse(player, "ineligible");
        }
        if (wanted.input == Graph.Input.HEAVY
                && !dataHold(player, weapon)
                && Staminas.get(player) < CombatConfig.get().heavyCost()) {
            state.wanted = null;
            return Inbox.refuse(player, "stamina");
        }
        double now = now(player) + EPSILON;
        Run run = Engine.of(player).orElse(null);
        if (run != null) {
            if (Rules.trial(run)) {
                if (state.rolling || state.body == null || !state.body.grip.holds(player)) {
                    state.wanted = null;
                    return false;
                }
                state.counted = wanted;
                state.wanted = null;
                return true;
            }
            if (state.body == null || !state.body.grip.holds(player)) {
                return true;
            }
            state.wanted = null;
            if (wanted.branch != null && state.body.weapon.id().equals(weapon.id())) {
                state.counted = wanted;
                return true;
            }
            if (!state.body.weapon.id().equals(weapon.id())
                    || !Engine.queue(player, wanted.input, wanted.held)) {
                return false;
            }
            state.counted = wanted;
            return true;
        }
        if (now < Rolls.freeAt(player) || now < state.lockedUntil || now < Swings.freeAt(player)) {
            return true;
        }
        state.wanted = null;
        return begin(player, state, weapon, wanted);
    }

    private static boolean dataHold(ServerPlayer player, Weapon weapon) {
        return weapon.moves()
                .heavy()
                .flatMap(id -> MoveData.plan(player.registryAccess(), id))
                .map(plan -> !plan.graph().charges().isEmpty())
                .orElse(false);
    }

    private static boolean begin(ServerPlayer player, State state, Weapon weapon, Wanted wanted) {
        Run last = state.last;
        boolean same =
                last != null
                        && state.ended.weapon.id().equals(weapon.id())
                        && state.ended.grip.holds(player);
        // A link leads on with the same combo. Everything else is a new one.
        Body ended = state.ended;
        boolean trial = same && Rules.trial(last);
        if (trial) {
            ((LivingEntityAccessor) player).slop_combat$updateEquipment();
        }
        double at = Double.isNaN(state.linkAt) ? now(player) : state.linkAt;
        Optional<Run> next =
                wanted.branch != null
                        ? Optional.empty()
                        : trial
                                ? Rules.link(player, last, wanted.order, at, ended.facts)
                                : same
                                        ? Rules.link(
                                                last,
                                                wanted.input,
                                                wanted.held,
                                                at,
                                                Wish.from(player, false, false))
                                        : Optional.empty();
        if (trial && wanted.branch == null && next.isEmpty()) {
            ended.breakCredit();
            state.answer(Result.REFUSED);
            return false;
        }
        if (next.isPresent()) {
            if (!trial && Live.on())
                Sync.source(player, last)
                        .row(
                                TraceEvent.Kind.YIELD,
                                "",
                                new TraceEvent.Choice(
                                        Live.name(wanted.input),
                                        wanted.held.code(),
                                        last.hurt() ? List.of("hit") : List.of(),
                                        next.get().plan().id().toString(),
                                        next.get().node(),
                                        ""));
            // The combo goes on.
            state.ended = null;
        }
        state.forgetLast();
        // Right after switching, the attributes are still the old item's.
        ((LivingEntityAccessor) player).slop_combat$updateEquipment();
        Swings.leave(player);
        double rolled = Rolls.endsAt(player);
        Body before = state.body;
        Body body = next.isPresent() ? ended : new Body(player, state, weapon, wanted.grip);
        state.body = body;
        state.counted = wanted;
        if (next.isEmpty() && !state.profiled && state.pinned) {
            Sync.pin(player, "v1", "", Double.NaN, List.of());
            state.pinned = false;
        }
        if (next.isEmpty() && state.profiled) {
            var bundle =
                    MoveData.bundle(player.registryAccess(), weapon.moves().light())
                            .result()
                            .orElseThrow();
            Sync.pin(player, bundle.manifest().revision(), "", Double.NaN, List.of());
            state.pinned = true;
        }
        boolean begun =
                next.isPresent()
                        ? Engine.start(body, next.get())
                        : ask(player, state, wanted)
                                .flatMap(ask ->
                                        Engine.attack(
                                                body,
                                                state.action + 1,
                                                ask,
                                                wanted.input,
                                                state.movement,
                                                state.phase))
                                .isPresent();
        if (begun) {
            if (wanted.branch != null)
                state.ready.put(wanted.branch.move(), now(player) + wanted.branch.cooldown());
            state.rollUsed = rolled;
            state.blockedAt = NEVER;
        } else {
            state.body = before;
            state.counted = null;
        }
        state.answer(begun ? Result.ACCEPTED : Result.REFUSED);
        return begun;
    }

    private static Optional<Ask> ask(ServerPlayer player, State state, Wanted wanted) {
        double rolled = Rolls.endsAt(player);
        if (wanted.branch != null)
            return Wish.of(
                    player,
                    wanted.branch.move(),
                    wanted.held,
                    rolled > state.rollUsed && now(player) - rolled <= AFTER_ROLL,
                    now(player) - state.blockedAt <= AFTER_BLOCK);
        return Wish.of(
                player,
                wanted.input,
                wanted.held,
                rolled > state.rollUsed && now(player) - rolled <= AFTER_ROLL,
                now(player) - state.blockedAt <= AFTER_BLOCK);
    }

    private static void tick(ServerPlayer player) {
        State state = state(player);
        state.movement.observe(player);
        if (!Swings.canFight(player)) {
            state.forgetKeys();
            state.forgetLast();
            return;
        }
        Engine.of(player)
                .ifPresent(run -> {
                    var rule = WeaponRule.of(run);
                    rule.tick(player, run);
                    var node = rule.redirect(player, run);
                    if (node != null && Engine.redirect(player, run, node)) state.counted = null;
                });
        checkPending(player, state);
        if (state.last != null
                && (!state.ended.grip.holds(player) || now(player) > Rules.expires(state.last))) {
            if (Rules.trial(state.last)) {
                state.answer(Result.EXPIRED);
                Weaving.cancel(state, Result.EXPIRED);
                state.forgetKeys();
            }
            state.forgetLast();
        }
        if (player.horizontalCollision
                && state.body != null
                && state.body.facts != null
                && Engine.of(player).isPresent()) state.body.facts.record(Profile.Condition.WALL);
        if (state.press != null) {
            if (!state.press.grip.holds(player)) {
                state.answer(Result.CANCELED);
                state.press = null;
                state.hold = false;
            } else if (state.hold && due(player, state)) {
                settle(player, state, Graph.Input.HEAVY);
            }
        }
        if (state.wanted != null) {
            if (!go(player, state)) state.answer(Result.REFUSED);
        }
        if (state.ability != null) {
            Weaving.go(player, state, false);
        }
    }

    /** What the action is that a run belongs to: the one that runs, or the one just before it. */
    public static Optional<Doing> doing(ServerPlayer player, Run run) {
        State state = PLAYERS.get(player.getUUID());
        return state == null
                ? Optional.empty()
                : Optional.ofNullable(state.doing.get(run.action()));
    }

    /** Whether a move keeps the player busy for longer than so many ticks. */
    public static boolean moving(ServerPlayer player, double ticks) {
        State state = PLAYERS.get(player.getUUID());
        return Engine.of(player)
                .filter(run ->
                        state != null && (state.counted != null || state.ability != null)
                                || run.part().flight().isPresent()
                                || run.end() > now(player) + ticks + EPSILON)
                .isPresent();
    }

    /**
     * Whether a swing of today's may begin: no move runs, and the time of one that was given up for
     * another weapon is over, give or take so many ticks.
     */
    public static boolean free(ServerPlayer player, double ticks) {
        State state = PLAYERS.get(player.getUUID());
        return !recovering(player)
                && Engine.of(player).isEmpty()
                && (state == null || now(player) + ticks + EPSILON >= state.lockedUntil);
    }

    /** Guard and knockdown interrupt every outstanding link, including a waiting roll. */
    public static void guard(ServerPlayer player) {
        State state = state(player);
        state.movement.guard(player);
        double end = Engine.of(player).map(Run::end).orElse(NEVER);
        if (Live.on()) {
            var live = Live.server(player);
            boolean down = Knockdown.active(player);
            if (down) live.row(TraceEvent.Kind.CANCEL, "knockdown", new TraceEvent.Marker());
            else
                live.row(
                        TraceEvent.Kind.GUARD,
                        Blocks.isUp(player) ? "weapon" : "shield",
                        new TraceEvent.Marker());
            Engine.of(player)
                    .ifPresent(run ->
                            Sync.source(player, run)
                                    .node(
                                            TraceEvent.Kind.CANCEL,
                                            run,
                                            "",
                                            down ? "knockdown" : "guard",
                                            now(player)));
            if (state.press != null || state.hold || state.down != null)
                live.row(TraceEvent.Kind.CANCEL, "press", new TraceEvent.Marker());
            if (state.wanted != null || state.pending != null || state.counted != null)
                live.row(TraceEvent.Kind.CANCEL, "queued", new TraceEvent.Marker());
            if (state.ability != null)
                live.row(TraceEvent.Kind.CANCEL, "ability", new TraceEvent.Marker());
            if (state.woven != null)
                live.row(TraceEvent.Kind.CANCEL, "weave", new TraceEvent.Marker());
            if (state.last != null)
                live.row(TraceEvent.Kind.CANCEL, "link", Live.state(state.last, ""));
        }
        state.guardUntil =
                Math.max(
                        state.guardUntil,
                        Math.max(Math.max(end, Swings.freeAt(player)), Rolls.freeAt(player)));
        state.forgetKeys();
        state.forgetLast();
        state.counted = null;
        state.rolling = false;
        state.linkAt = Double.NaN;
        state.blockedAt = NEVER;
        Rolls.guard(player);
        Swings.guard(player);
        Engine.stop(player);
        Sync.invalidate(player, "guard");
    }

    /** The usual early allowance cannot shorten a canceled move. */
    static boolean recovering(ServerPlayer player) {
        if (Walk.recovering(player) != null) return true;
        State state = PLAYERS.get(player.getUUID());
        return state != null && now(player) + EPSILON < state.guardUntil;
    }

    /** When a roll asked for now may begin, or empty if the move doesn't allow it. */
    public static OptionalDouble mayRoll(ServerPlayer player) {
        if (Walk.recovering(player) != null) return OptionalDouble.empty();
        double now = now(player);
        return Engine.of(player)
                .map(run -> Rules.roll(run, now))
                .orElseGet(() -> OptionalDouble.of(now));
    }

    /** A guard breaks trial credit even if it drops before the next tick. */
    public static void guarded(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        if (state == null) return;
        Body body = state.ended != null ? state.ended : state.body;
        if (body != null && body.trial && body.phrase != null) {
            body.breakCredit();
        }
    }

    /** A roll begins, or will as soon as {@link #mayRoll} said. It calls off the move. */
    public static void roll(ServerPlayer player) {
        Engine.roll(player);
        State state = PLAYERS.get(player.getUUID());
        if (state != null) {
            state.movement.steer(Steering.NONE);
            state.forgetKeys();
            if (Engine.of(player).filter(Rules::trial).isPresent()) {
                state.rolling = true;
                state.counted = null;
            }
            state.forgetLast();
        }
    }

    public static void respond(
            ServerPlayer player, Evade evade, Profile.Response response, int ticks) {
        if (!Swings.canFight(player)
                || !evade.grip().holds(player)
                || Engine.of(player).isPresent()) return;
        var state = state(player);
        state.forgetKeys();
        state.forgetLast();
        state.rolling = false;
        state.counted = null;
        // Keep the ordered milestones across the exit. The run still gets a fresh hit ledger.
        var body =
                state.body != null && state.body.evade == evade
                        ? state.body
                        : new Body(player, state, evade.weapon(), evade.grip());
        body.evade = evade;
        body.stroke = response.roll();
        state.cutting = false;
        state.body = body;
        if (response.perfect()) response = evade.perfect(player, state.movement, Crowd.of(player));
        Run run = evade.run(player, response, state.action + 1, now(player), ticks);
        var target =
                evade.bundle()
                        .root()
                        .profile()
                        .rules()
                        .orElseThrow()
                        .binding()
                        .responses()
                        .get(response);
        Sync.pin(
                player,
                evade.bundle().manifest().revision(),
                target.entry(),
                run.part().from(),
                List.of());
        state.pinned = true;
        Engine.start(body, run);
    }

    /** A player in a move, with one weapon, from its beginning to its end. */
    static final class Body implements Fighter, Course.Decisions {
        final ServerPlayer player;
        final State state;
        final Weapon weapon;
        final Grip grip;
        @Nullable Phrase phrase;
        int click;
        // The running action, or null between two moves.
        @Nullable Doing now;
        boolean hurt;
        boolean trial;
        // The running action is an ability's: no click of the combo.
        boolean borrowed;
        boolean autoTried;
        @Nullable Evade evade;
        boolean stroke;
        @Nullable Rules.Facts facts;

        Body(ServerPlayer player, State state, Weapon weapon, Grip grip) {
            this.player = player;
            this.state = state;
            this.weapon = weapon;
            this.grip = grip;
        }

        private void breakCredit() {
            if (trial && phrase != null) {
                phrase.reset();
                Combos.over(player, phrase, false);
            }
        }

        @Override
        public LivingEntity body() {
            return player;
        }

        @Override
        public boolean able(Run run) {
            return Swings.canFight(player) && grip.holds(player);
        }

        boolean cutting() {
            return state.cutting;
        }

        @Override
        public boolean aims(Entity target) {
            return PlayerStrikes.aims(player, target);
        }

        @Override
        public boolean strike(Run run, Graph.Blow blow, Contact contact, Entity victim) {

            // The knight's straight point stops on the first body. Rim sweeps still cleave.
            if (hurt
                    && run.node().equals("thrust")
                    && run.plan().id().toString().equals("slop_combat:knight")) return false;
            // Only enemies count for a full combo. Asked first, as the blow may kill it.
            boolean enemy = Targets.sweptUp(player, victim);
            boolean keep =
                    player.isSprinting() && Rules.trial(run) && Rules.motion(run).keepSprint();
            var resolution = WeaponRule.of(run).beforeHit(player, run, blow, contact, victim);
            if (resolution != WeaponRule.Resolution.NORMAL) {
                boolean stored = resolution == WeaponRule.Resolution.STORED && enemy;
                hurt |= stored;
                if (stored && facts != null) facts.contact();
                return stored;
            }
            var result = PlayerStrikes.resolve(player, run, blow, contact, victim);
            boolean done = result != null;
            if (keep && player.isAlive() && !player.isShiftKeyDown()) player.setSprinting(true);
            if (facts != null) {
                facts.contact();
                if (done && state.movement.hang(player, run)) Walk.hang(player, run);
            }
            hurt |= done && enemy;
            if (done) {
                WeaponRule.of(run).hit(player, run, blow, victim);
                Weaving.struck(this, run, blow, result);
            }
            // An ability's blow is no click of the combo.
            if (done && enemy && !borrowed && now != null && !now.heavy) {
                if (Rules.trial(run))
                    phrase.hit(
                            run.plan()
                                    .profile()
                                    .rules()
                                    .orElseThrow()
                                    .nodes()
                                    .get(run.node())
                                    .milestone()
                                    .isPresent());
                Entity whole =
                        result.owner() instanceof EnderDragonPart part
                                ? part.parentMob
                                : result.owner();
                if (whole instanceof LivingEntity living) {
                    Combos.hits(player, phrase, living);
                }
            }
            return done;
        }

        @Override
        public double due(Run run) {
            if (evade != null
                            && (run.dodge() == null
                                    || Rolls.perfectDodge(player) != null
                                            && evade.has(Profile.Response.PERFECT_DODGE))
                    || borrowed
                    || state.rolling) return Double.POSITIVE_INFINITY;
            if (run.charge() != null)
                return Rules.trial(run)
                        ? Math.min(run.end(), Math.max(run.start(), state.release))
                        : run.before() == 0
                                ? run.end()
                                : Math.min(run.end(), Math.max(run.start(), state.release));
            double at =
                    autoTried
                            ? Double.POSITIVE_INFINITY
                            : facts.automatic(player, run, now(player));
            if (state.ability != null) at = Math.min(at, state.ability.order().due(run));
            if (state.counted != null) at = Math.min(at, state.counted.order.due(run));
            return at;
        }

        @Override
        @Nullable
        public Run decide(Run run, double at) {
            if (!able(run) || !may(player)) {
                state.forgetKeys();
                state.counted = null;
                autoTried = true;
                return null;
            }
            ((LivingEntityAccessor) player).slop_combat$updateEquipment();
            if (run.charge() != null) {
                Run next = run.charge().advance(run, at, state.release <= at);
                if (next.charge() == null)
                    Swings.slow(
                            player, weapon.moveset() == null ? 1 : weapon.moveset().moveSpeed());
                if (run.plan().profile().rules().isEmpty()) return next;
                var bundle =
                        MoveData.bundle(player.registryAccess(), run.plan().id())
                                .result()
                                .orElseThrow();
                Sync.pin(player, bundle.manifest().revision(), "", next.part().from(), List.of());
                return next;
            }
            if (state.ability != null && state.ability.order().due(run) <= at) {
                Run ability = Weaving.pick(this, run, at);
                if (ability != null) return ability;
            }
            Wanted wanted = state.counted;
            if (wanted != null && wanted.order.due(run) <= at) {
                boolean ready =
                        state.pending != null
                                && Inbox.current(player, state.pending)
                                && (wanted.input != Graph.Input.HEAVY
                                        || Staminas.get(player) >= CombatConfig.get().heavyCost());
                Run next =
                        ready
                                ? Rules.link(player, run, wanted.order, at, facts).orElse(null)
                                : null;
                if (next == null) breakCredit();
                state.answer(next == null ? Result.REFUSED : Result.ACCEPTED);
                if (next != null) {
                    Weaving.cancel(state, Result.CANCELED);
                    return next;
                }
                state.counted = null;
            }
            var auto = Rules.Order.automatic(run);
            if (autoTried || facts.automatic(player, run, now(player)) > at) return null;
            autoTried = true;
            return Rules.link(player, run, auto, at, facts).orElse(null);
        }

        @Override
        public void beat(Run run, Beat beat, String name) {
            if (beat == Beat.NODE) WeaponRule.of(run).entered(player, run);
            if (beat == Beat.NODE
                    && stroke
                    && run.dodge() == null
                    && !run.response(Profile.Response.ROLL)) {
                stroke = false;
                evade = null;
                state.rollUsed = Rolls.endsAt(player);
                Rolls.linked(player);
            }
            if (beat == Beat.NODE && Rules.trial(run)) {
                autoTried = false;
                if (state.doing.containsKey(run.action())) {
                    double release = state.release;
                    state.forgetKeys();
                    if (run.charge() != null) state.release = release;
                    state.counted = null;
                }
                state.movement.enter(player, run);
                facts = new Rules.Facts(state.movement);

                if (run.ask().from().contains(Graph.From.PERFECT_BLOCK))
                    facts.record(Profile.Condition.PERFECT);
            }
            // A landing goes on in the same action.
            if (beat == Beat.NODE && !state.doing.containsKey(run.action())) {
                begins(run);
            }
            if (beat == Beat.NODE && trial && !borrowed) {
                var node = run.plan().profile().rules().orElseThrow().nodes().get(run.node());
                phrase.visit(node.milestone().orElse(null));
                // The grant paid for entry. Ordinary decisions own the return, including late taps.
                if (evade != null && !stroke && !node.exits().isEmpty()) evade = null;
            }
        }

        private void begins(Run run) {
            Wanted why = state.counted;
            state.counted = null;
            finish(true);
            trial = Rules.trial(run);
            if (trial) PlayerStrikes.enter(player, run);
            state.action = run.action();
            borrowed = Weaving.begins(this, run);
            boolean heavy = !borrowed && why != null && why.input == Graph.Input.HEAVY;
            if (!borrowed) {
                boolean anew = phrase == null;
                if (trial) {
                    if (anew) {
                        var light =
                                MoveData.plan(player.registryAccess(), weapon.moves().light())
                                        .orElseThrow();
                        phrase =
                                new Phrase(
                                        light.profile()
                                                .rules()
                                                .orElseThrow()
                                                .binding()
                                                .milestones());
                    }
                    var node = run.plan().profile().rules().orElseThrow().nodes().get(run.node());
                    int step = phrase.step(node.milestone().orElse(""));
                    click = step == 0 ? click + 1 : step;
                    anew |= step == 1;
                } else {
                    click++;
                    if (anew) phrase = new Phrase(run.plan().graph());
                    anew |= phrase.begins(run.node());
                }
                if (heavy) {
                    Combos.breaks(player);
                } else if (anew) {
                    Combos.begins(player, phrase);
                }
            }
            hurt = false;
            now =
                    new Doing(
                            weapon.id(),
                            weapon.pair(),
                            heavy,
                            heavy ? 1 : Math.max(1, click),
                            Swings.fullCombos(player, weapon.id()));
            state.doing.keySet().removeIf(action -> action < run.action() - 1);
            state.doing.put(run.action(), now);
            if (heavy && run.plan().graph().charges().isEmpty()) {
                // There was enough at the press. Paid as it starts, and nothing comes back.
                double cost = CombatConfig.get().heavyCost();
                Staminas.spend(player, Math.min(cost, Staminas.get(player)));
            }
            Swings.slow(
                    player,
                    run.charge() != null
                            ? run.charge().walk()
                            : weapon.moveset() == null ? 1 : weapon.moveset().moveSpeed());
            // Neither payment spends the armor trim reserved for the next click.
            if (evade == null) CombatSignals.SWING.invoker().onSwing(player, heavy);
        }

        /** An action is over. What it earns counts from the next one on. */
        private void finish(boolean normal) {
            if (now == null) {
                return;
            }
            boolean heavy = now.heavy;
            now = null;
            if (borrowed) {
                // The count for a full combo doesn't see an ability.
                borrowed = false;
                return;
            }
            boolean full =
                    trial ? phrase.complete(normal && hurt && !heavy) : phrase.over(hurt && !heavy);
            if (Live.on() && full)
                Live.server(player)
                        .row(TraceEvent.Kind.MILESTONE, "full_combo", new TraceEvent.Marker());
            if (full && player.isAlive()) {
                Combos.over(player, phrase, true);
                weapon.moveset()
                        .fullCombo()
                        .ifPresent(reward -> Swings.earn(player, weapon.id(), reward));
            } else if (!hurt) {
                Combos.over(player, phrase, false);
            }
        }

        @Override
        public void over(Run run, End end) {
            WeaponRule.of(run).over(player, run);
            try {
                ended(run, end);
            } finally {
                if (end == End.ROLLED) Rolls.stroke(player);
            }
        }

        private void ended(Run run, End end) {
            finish(end == End.DONE);
            if (trial && end != End.DONE && phrase != null) phrase.reset();
            Swings.slow(player, 1);
            if (evade != null) {
                state.rolling = false;
                state.forgetKeys();
                state.counted = null;
                if (stroke && end == End.DONE) Rolls.exit(player, evade);
                if (Engine.of(player).isEmpty()) Combos.over(player, phrase, false);
                if (end == End.STOPPED && !grip.holds(player)) state.lockedUntil = run.end();
                Rolls.moveOver(player, end == End.ROLLED);
                return;
            }
            Wanted unspent = state.counted;
            state.counted = null;
            Weaving.Ended ability = Weaving.ended(this, run, end);
            if (Rules.trial(run)) {
                state.rolling = false;
                if (end != End.DONE) {
                    state.forgetKeys();
                    state.forgetLast();
                    Combos.over(player, phrase, false);
                    Rolls.moveOver(player, end == End.ROLLED);
                    if (end == End.ROLLED
                            && ability == null
                            && Rolls.isRolling(player)
                            && Engine.of(player).isEmpty()) {
                        facts.record(Profile.Condition.ROLL);
                        state.ended = this;
                        state.last = run;
                    }
                    if (end == End.STOPPED && !grip.holds(player)) state.lockedUntil = run.end();
                    return;
                }
                Run back = ability == null ? run : ability.back();
                if (back == null) {
                    state.forgetKeys();
                    Combos.over(player, phrase, false);
                    return;
                }
                state.last = back;
                state.ended = this;
                if (state.ability != null && Weaving.go(player, state, false)) return;
                if (unspent != null) {
                    state.linkAt = run.end();
                    state.wanted =
                            ability == null
                                    ? unspent
                                    : new Wanted(
                                            unspent.input,
                                            unspent.held,
                                            unspent.grip,
                                            Rules.Order.attack(
                                                    unspent.input,
                                                    unspent.held,
                                                    run.end(),
                                                    run.end()));
                    if (!go(player, state)) state.answer(Result.REFUSED);
                    state.linkAt = Double.NaN;
                }
                return;
            }
            if (end != End.DONE) {
                state.forgetKeys();
                Combos.over(player, phrase, false);
                state.forgetLast();
            } else if (!Weaving.follows(this, run, ability)) {
                // After an ability a press goes on from the node it came out of, if it hands back.
                Run last = ability == null ? run : ability.back();
                if (last == null) {
                    // Nothing goes on after it, so the combo it came out of is over.
                    Combos.over(player, phrase, false);
                }
                state.ended = last == null ? null : this;
                state.last = last;
                if (unspent != null) {
                    // It counted, but the move had nothing for it: a new one begins.
                    state.wanted = unspent;
                    state.linkAt = ability == null || last == null ? Double.NaN : last.end();
                    go(player, state);
                    state.linkAt = Double.NaN;
                }
            }
            if (end == End.STOPPED && !grip.holds(player)) {
                // Changing weapons is no way to strike sooner.
                state.lockedUntil = run.end();
            }
            Rolls.moveOver(player, end == End.ROLLED);
        }
    }
}
