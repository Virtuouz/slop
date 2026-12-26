package io.github.virtuouz.slop.magic.impl.cast;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.Rolling;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.Messages;
import io.github.virtuouz.slop.magic.impl.Parts;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.magic.impl.spell.Missile;
import io.github.virtuouz.slop.magic.impl.spell.SpellAction;
import io.github.virtuouz.slop.magic.impl.trace.Grade;
import io.github.virtuouz.slop.magic.impl.trace.Judge;
import io.github.virtuouz.slop.magic.impl.trace.TracePoint;
import io.github.virtuouz.slop.magic.impl.trace.Verdict;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * The server's side of casting: a sigil is begun, its trace judged, the spell waits in the hand and
 * is released. The player's game only says what the hand did. Whatever doesn't fit is dropped
 * without a word in the log, as a slow connection can cause it too.
 */
public final class Casting {
    /** What the player's game may be ahead of the server, in ticks. */
    private static final int AHEAD = 5;

    /** How much later than allowed a trace may arrive. */
    private static final int LATE = 40;

    private static final int BOLT_COLOR = 0xCFC4E8;

    private static final Map<UUID, State> PLAYERS = new HashMap<>();

    private Casting() {}

    private enum Phase {
        IDLE,
        TRACING,
        WAITING
    }

    private static final class State {
        final ServerPlayer player;
        Phase phase = Phase.IDLE;
        // Counts up in the player's game, so that a late answer isn't taken for the next sigil's.
        int number;
        MagicData.Known spell;
        Grade grade = Grade.FAILED;
        ServerLevel level;
        int until;
        int boltAt;

        State(ServerPlayer player) {
            this.player = player;
        }
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(
                Parts.CASTING.server(
                        server -> server.getPlayerList().getPlayers().forEach(Casting::tick)));
        CombatSignals.ROLL.register((player, start, direction) -> rolled(player));
        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> Cooldowns.send(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            State state = PLAYERS.remove(handler.player.getUUID());
            // Leaving is no way around the price of a spell that was never released.
            if (state != null && state.phase == Phase.WAITING) {
                fizzle(state);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PLAYERS.clear();
            Cooldowns.clear();
        });
    }

    /** After death it is another player to the game, with nothing in the hand. */
    private static State state(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        if (state == null || state.player != player) {
            state = new State(player);
            PLAYERS.put(player.getUUID(), state);
        }
        return state;
    }

    public static boolean isTracing(ServerPlayer player) {
        return state(player).phase == Phase.TRACING;
    }

    /** How good the spell in the player's hand is, or empty if none waits there. */
    public static Optional<Grade> waiting(ServerPlayer player) {
        State state = state(player);
        return state.phase == Phase.WAITING ? Optional.of(state.grade) : Optional.empty();
    }

    /**
     * The player's game begins to trace.
     *
     * @param page of the book in the hand
     */
    public static boolean begin(ServerPlayer player, int number, int page) {
        State state = state(player);
        List<ResourceLocation> pages = MagicItems.pages(player);
        Optional<MagicData.Known> spell =
                page < 0 || page >= pages.size()
                        ? Optional.empty()
                        : MagicData.spell(player.registryAccess(), pages.get(page));
        if (state.phase == Phase.WAITING
                || spell.isEmpty()
                || !free(player)
                || Cooldowns.left(player, spell.get().id()) > AHEAD) {
            // The spell that waits stays, as do its answers' numbers.
            Messages.send(player, new Messages.Ended(number));
            return false;
        }
        player.resetLastActionTime();
        state.phase = Phase.TRACING;
        state.number = number;
        state.spell = spell.get();
        state.level = player.serverLevel();
        state.until = now(player) + MagicConfig.ticks(MagicConfig.get().traceSeconds()) + LATE;
        return true;
    }

    /** The player let go of the key. */
    public static void stop(ServerPlayer player, int number) {
        State state = state(player);
        if (state.phase == Phase.TRACING && state.number == number) {
            state.phase = Phase.IDLE;
        }
    }

    /**
     * What the hand drew. What the player's game thinks of it doesn't come with it. Each trace that
     * is judged costs a cooldown or puts a spell into the hand, so nobody can have the server judge
     * without end.
     */
    public static void trace(ServerPlayer player, int number, List<TracePoint> points) {
        State state = state(player);
        if (state.phase != Phase.TRACING || state.number != number) {
            return;
        }
        if (!free(player) || !holds(state)) {
            end(state);
            return;
        }
        MagicConfig config = MagicConfig.get();
        boolean late =
                !points.isEmpty() && points.getLast().time() > config.traceSeconds() * 1000 + 1000;
        Verdict verdict = Judge.judge(state.spell.sigil(), points, config.judging());
        Grade grade = late ? Grade.FAILED : verdict.grade();
        Messages.send(player, new Messages.Judged(number, grade));
        if (grade == Grade.FAILED) {
            fizzle(state);
            return;
        }
        state.phase = Phase.WAITING;
        state.grade = grade;
        state.until = now(player) + MagicConfig.ticks(config.waitSeconds());
    }

    /** The attack key: releases the spell that waits, or shoots the wand's own bolt. */
    public static boolean attack(ServerPlayer player) {
        State state = state(player);
        if (!free(player) || !MagicItems.holdsWand(player) || state.phase == Phase.TRACING) {
            return false;
        }
        player.resetLastActionTime();
        MagicConfig config = MagicConfig.get();
        if (state.phase == Phase.WAITING) {
            if (!holds(state)) {
                return false;
            }
            MagicData.Known spell = state.spell;
            state.phase = Phase.IDLE;
            // The click that releases isn't the wand's next bolt too.
            state.boltAt = now(player) + config.bolt().ticks();
            Cooldowns.start(
                    player,
                    spell.id(),
                    MagicConfig.ticks(spell.spell().cooldown() * config.cooldownFactor()));
            Messages.send(player, new Messages.Ended(state.number));
            spell.spell()
                    .action()
                    .cast(
                            new SpellAction.Cast(
                                    player, config.strength(state.grade), spell.spell().color()));
            return true;
        }
        // A tick early is the connection's doing.
        if (now(player) < state.boltAt - 1) {
            return false;
        }
        state.boltAt = Math.max(now(player), state.boltAt) + config.bolt().ticks();
        MagicConfig.Bolt bolt = config.bolt();
        Missiles.shoot(
                player,
                new Missile(bolt.damage(), bolt.speed(), bolt.range(), 0),
                BOLT_COLOR,
                false);
        return true;
    }

    /** A roll calls the sigil off. A spell in the hand stays there. */
    private static void rolled(ServerPlayer player) {
        State state = state(player);
        if (state.phase == Phase.TRACING) {
            end(state);
        }
    }

    private static void tick(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        if (state == null || state.phase == Phase.IDLE) {
            return;
        }
        if (state.player != player || !player.isAlive()) {
            Phase phase = state.phase;
            state.phase = Phase.IDLE;
            Messages.send(player, new Messages.Ended(state.number));
            if (phase == Phase.WAITING) {
                fizzle(state);
            }
        } else if (now(player) >= state.until
                || !holds(state)
                || player.serverLevel() != state.level) {
            boolean lost = state.phase == Phase.WAITING;
            end(state);
            if (lost) {
                fizzle(state);
            }
        }
    }

    private static void end(State state) {
        state.phase = Phase.IDLE;
        Messages.send(state.player, new Messages.Ended(state.number));
    }

    private static void fizzle(State state) {
        state.phase = Phase.IDLE;
        Cooldowns.start(
                state.player,
                state.spell.id(),
                MagicConfig.ticks(MagicConfig.get().fizzleSeconds()));
    }

    private static boolean holds(State state) {
        return MagicItems.pages(state.player).contains(state.spell.id());
    }

    private static boolean free(ServerPlayer player) {
        return player.isAlive()
                && !player.isSpectator()
                && !player.isSleeping()
                && !player.isUsingItem()
                && !Held.is(player)
                && !Rolling.is(player);
    }

    private static int now(ServerPlayer player) {
        return player.server.getTickCount();
    }
}
