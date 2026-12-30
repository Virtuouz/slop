package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.AttackKey;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.combat.impl.Combos;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.Staminas;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Beat;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.mixin.LivingEntityAccessor;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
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

    private record Press(long at, Steering held, Grip grip) {}

    record Wanted(Graph.Input input, Steering held, Grip grip) {}

    /** What the hands hold. Read from the inventory: during a hit they answer for each other. */
    record Grip(int slot, Item main, @Nullable Item off) {
        static Grip of(ServerPlayer player, Weapon weapon) {
            return of(player, weapon.pair().isPresent());
        }

        static Grip of(ServerPlayer player, boolean pair) {
            Inventory inventory = player.getInventory();
            return new Grip(
                    inventory.selected,
                    inventory.items.get(inventory.selected).getItem(),
                    pair ? inventory.offhand.getFirst().getItem() : null);
        }

        boolean holds(ServerPlayer player) {
            Inventory inventory = player.getInventory();
            return inventory.selected == slot
                    && inventory.items.get(slot).is(main)
                    && (off == null || inventory.offhand.getFirst().is(off));
        }
    }

    static final class State {
        ServerPlayer player;
        // The key is down, and it isn't settled yet whether it is a tap.
        @Nullable Press press;
        boolean hold;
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
        double rollUsed = NEVER;
        double blockedAt = NEVER;
        // An ability's press that waits for its turn, and the ability whose move runs.
        @Nullable Weaving.Kept ability;
        @Nullable Weaving.Running woven;
        // When a press counts that goes on from the node an ability handed back, or not a number.
        double linkAt = Double.NaN;

        void forgetKeys() {
            press = null;
            hold = false;
            wanted = null;
            ability = null;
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
        ServerTickEvents.END_SERVER_TICK.register(
                server -> server.getPlayerList().getPlayers().forEach(PlayerMoves::tick));
        CombatSignals.PERFECT_BLOCK.register((defender, source, prevented) -> {
            if (defender instanceof ServerPlayer player) {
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
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PLAYERS.clear());
    }

    private static State state(ServerPlayer player) {
        State state = PLAYERS.computeIfAbsent(player.getUUID(), id -> new State());
        if (state.player != player) {
            // Somebody new, or the same one after death. The number of the action goes on.
            state.player = player;
            state.forgetKeys();
            state.forgetLast();
        }
        return state;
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
        return switch (message.kind()) {
            case PRESS -> press(player, state, Steering.of(message.held()));
            case RELEASE -> state.press != null && settle(player, state, Graph.Input.LIGHT);
            case HOLD -> {
                if (state.press == null || state.hold) {
                    yield false;
                }
                state.hold = true;
                yield !due(player, state) || settle(player, state, Graph.Input.HEAVY);
            }
            case ABILITY -> Weaving.press(player, state, message);
        };
    }

    private static boolean press(ServerPlayer player, State state, Steering held) {
        state.press = null;
        state.hold = false;
        Weapon weapon = Weapon.of(player).orElse(null);
        if (weapon == null || !may(player) || !counts(player, state, weapon)) {
            return false;
        }
        player.resetLastActionTime();
        state.press = new Press(now(player), held, Grip.of(player, weapon));
        return weapon.moves().heavy().isPresent() || settle(player, state, Graph.Input.LIGHT);
    }

    static boolean may(ServerPlayer player) {
        return Swings.canFight(player)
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
                || soon + AttackKey.GRACE < Rolls.endsAt(player)) {
            return false;
        }
        Run run = Engine.of(player).orElse(null);
        // A changed grip means this press is the next weapon's.
        if (run == null || state.body == null || !state.body.grip.holds(player)) return true;
        if (!state.body.weapon.id().equals(weapon.id())) return false;
        var profile = Presses.profile(player, run);
        return profile.rules().isEmpty()
                ? soon >= Rules.open(run)
                : Presses.accepts(profile, run, now(player), weapon.moves().heavy().isPresent());
    }

    /** Whether the key was down long enough. The player's game counts the press's own tick too. */
    private static boolean due(ServerPlayer player, State state) {
        return now(player) >= state.press.at + CombatConfig.get().holdTicks() - 1;
    }

    private static boolean settle(ServerPlayer player, State state, Graph.Input input) {
        Press press = state.press;
        state.press = null;
        state.hold = false;
        if (!press.grip.holds(player)) {
            return false;
        }
        state.wanted = new Wanted(input, press.held, press.grip);
        return go(player, state);
    }

    /** Gives what is wanted to the running move, or begins one. False if nothing comes of it. */
    private static boolean go(ServerPlayer player, State state) {
        Wanted wanted = state.wanted;
        Weapon weapon = Weapon.of(player).orElse(null);
        if (weapon == null
                || !wanted.grip.holds(player)
                || !may(player)
                || weapon.move(wanted.input).isEmpty()
                || wanted.input == Graph.Input.HEAVY
                        && Staminas.get(player) < CombatConfig.get().heavyCost()) {
            state.wanted = null;
            return false;
        }
        double now = now(player) + EPSILON;
        Run run = Engine.of(player).orElse(null);
        if (run != null) {
            if (state.body == null || !state.body.grip.holds(player) || now < Rules.open(run)) {
                return true;
            }
            state.wanted = null;
            if (!state.body.weapon.id().equals(weapon.id())
                    || !Engine.press(player, wanted.input, wanted.held)) {
                return false;
            }
            state.counted = wanted;
            return true;
        }
        if (now < Rolls.endsAt(player) || now < state.lockedUntil || now < Swings.freeAt(player)) {
            return true;
        }
        state.wanted = null;
        return begin(player, state, weapon, wanted);
    }

    private static boolean begin(ServerPlayer player, State state, Weapon weapon, Wanted wanted) {
        Run last = state.last;
        boolean same =
                last != null
                        && state.ended.weapon.id().equals(weapon.id())
                        && state.ended.grip.holds(player);
        // A link leads on with the same combo. Everything else is a new one.
        Body ended = state.ended;
        Optional<Run> next =
                same
                        ? Rules.link(
                                last,
                                wanted.input,
                                wanted.held,
                                Double.isNaN(state.linkAt) ? now(player) : state.linkAt)
                        : Optional.empty();
        if (next.isPresent()) {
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
        boolean begun =
                next.isPresent()
                        ? Engine.start(body, next.get())
                        : ask(player, state, wanted)
                                .flatMap(ask -> Engine.start(body, state.action + 1, ask))
                                .isPresent();
        if (begun) {
            state.rollUsed = rolled;
            state.blockedAt = NEVER;
        } else {
            state.body = before;
            state.counted = null;
        }
        return begun;
    }

    private static Optional<Ask> ask(ServerPlayer player, State state, Wanted wanted) {
        double rolled = Rolls.endsAt(player);
        return Wish.of(
                player,
                wanted.input,
                wanted.held,
                rolled > state.rollUsed && now(player) - rolled <= AFTER_ROLL,
                now(player) - state.blockedAt <= AFTER_BLOCK);
    }

    private static void tick(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        if (state == null) {
            return;
        }
        if (!Swings.canFight(player)) {
            state.forgetKeys();
            state.forgetLast();
            return;
        }
        if (state.last != null
                && (!state.ended.grip.holds(player)
                        || now(player) > state.last.end() + state.last.plan().graph().keep())) {
            state.forgetLast();
        }
        if (state.press != null) {
            if (!state.press.grip.holds(player)) {
                state.press = null;
                state.hold = false;
            } else if (state.hold && due(player, state)) {
                settle(player, state, Graph.Input.HEAVY);
            }
        }
        if (state.wanted != null) {
            go(player, state);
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
        return Engine.of(player).isEmpty()
                && (state == null || now(player) + ticks + EPSILON >= state.lockedUntil);
    }

    /** When a roll asked for now may begin, or empty if the move doesn't allow it. */
    public static OptionalDouble mayRoll(ServerPlayer player) {
        double now = now(player);
        return Engine.of(player)
                .map(run -> Rules.roll(run, now))
                .orElseGet(() -> OptionalDouble.of(now));
    }

    /** A roll begins, or will as soon as {@link #mayRoll} said. It calls off the move. */
    public static void roll(ServerPlayer player) {
        Engine.roll(player);
        State state = PLAYERS.get(player.getUUID());
        if (state != null) {
            state.forgetKeys();
            state.forgetLast();
        }
    }

    /** A player in a move, with one weapon, from its beginning to its end. */
    static final class Body implements Fighter {
        final ServerPlayer player;
        final State state;
        final Weapon weapon;
        final Grip grip;
        @Nullable Phrase phrase;
        int click;
        // The running action, or null between two moves.
        @Nullable Doing now;
        boolean hurt;
        // The running action is an ability's: no click of the combo.
        boolean borrowed;

        Body(ServerPlayer player, State state, Weapon weapon, Grip grip) {
            this.player = player;
            this.state = state;
            this.weapon = weapon;
            this.grip = grip;
        }

        @Override
        public LivingEntity body() {
            return player;
        }

        @Override
        public boolean able(Run run) {
            return Swings.canFight(player) && grip.holds(player);
        }

        @Override
        public boolean aims(Entity target) {
            return PlayerStrikes.aims(player, target);
        }

        @Override
        public boolean strike(Run run, Graph.Blow blow, Contact contact, Entity victim) {
            // Only enemies count for a full combo. Asked first, as the blow may kill it.
            boolean enemy = Targets.sweptUp(player, victim);
            Weaving.strikes(this);
            boolean done = PlayerStrikes.strike(player, run, blow, contact, victim);
            hurt |= done && enemy;
            if (done) {
                Weaving.struck(this, run, blow, victim);
            }
            // An ability's blow is no click of the combo.
            if (done && enemy && !borrowed && now != null && !now.heavy) {
                Entity whole = victim instanceof EnderDragonPart part ? part.parentMob : victim;
                if (whole instanceof LivingEntity living) {
                    Combos.hits(player, phrase, living);
                }
            }
            return done;
        }

        @Override
        public void beat(Run run, Beat beat, String name) {
            // A landing goes on in the same action.
            if (beat == Beat.NODE && !state.doing.containsKey(run.action())) {
                begins(run);
            }
        }

        private void begins(Run run) {
            Wanted why = state.counted;
            state.counted = null;
            finish();
            state.action = run.action();
            borrowed = Weaving.begins(this, run);
            boolean heavy = !borrowed && why != null && why.input == Graph.Input.HEAVY;
            if (!borrowed) {
                click++;
                boolean anew = phrase == null;
                if (anew) {
                    phrase = new Phrase(run.plan().graph());
                }
                anew |= phrase.begins(run.node());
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
            if (heavy) {
                // There was enough at the press. Paid as it starts, and nothing comes back.
                double cost = CombatConfig.get().heavyCost();
                Staminas.spend(player, Math.min(cost, Staminas.get(player)));
            }
            Swings.slow(player, weapon.moveset() == null ? 1 : weapon.moveset().moveSpeed());
            CombatSignals.SWING.invoker().onSwing(player, heavy);
        }

        /** An action is over. What it earns counts from the next one on. */
        private void finish() {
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
            boolean full = phrase.over(hurt && !heavy);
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
            finish();
            Swings.slow(player, 1);
            Wanted unspent = state.counted;
            state.counted = null;
            Weaving.Ended ability = Weaving.ended(this, run, end);
            if (end != End.DONE) {
                state.ability = null;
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
