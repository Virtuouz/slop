package io.github.virtuouz.slop.magic.impl.cast;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.Rolling;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.magic.api.Source;
import io.github.virtuouz.slop.magic.impl.Focus;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.Messages;
import io.github.virtuouz.slop.magic.impl.Parts;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.magic.impl.trace.Grade;
import io.github.virtuouz.slop.magic.impl.trace.Judge;
import io.github.virtuouz.slop.magic.impl.trace.TracePoint;
import io.github.virtuouz.slop.magic.impl.trace.Verdict;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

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

    /**
     * No hand draws a line faster than this, in halves of the sigil's square a second. What claims
     * to be faster waits that long.
     */
    private static final double HAND = 12;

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
        int begun;
        int until;
        // From then on the spell may leave the hand, and whether the player already wants it to.
        int ready;
        boolean released;
        int boltAt;
        Channel channel;
        ForceStaff forceStaff;

        ForceStaff forceStaff() {
            if (forceStaff == null) forceStaff = new ForceStaff();
            return forceStaff;
        }

        State(ServerPlayer player) {
            this.player = player;
        }
    }

    public static boolean reflect(
            ServerPlayer p, net.minecraft.world.entity.projectile.AbstractArrow arrow) {
        return ForceStaff.isForceStaff(p.getUseItem())
                && state(p).forceStaff()
                        .block(p, p.damageSources().arrow(arrow, arrow.getOwner()), now(p));
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(
                Parts.CASTING.server(server -> {
                    server.getPlayerList().getPlayers().forEach(Casting::tick);
                    States.tick(server);
                }));
        Cooldowns.register();
        Rolling.replaceWhen(player ->
                ForceStaff.isForceStaff(player.getMainHandItem())
                        && Stagger.recovery(player) == null);
        Prison.register();
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(amount > 0
                        && entity instanceof ServerPlayer player
                        && ForceStaff.isForceStaff(player.getUseItem())
                        && state(player).forceStaff().block(player, source, now(player))));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayer p
                    && !blocked
                    && taken > 0
                    && source.getEntity() instanceof LivingEntity attacker
                    && attacker != p) {
                var forceStaff = state(p).forceStaff;
                if (forceStaff != null && forceStaff.gathering(now(p))) forceStaff.interrupt();
            }
        });
        CombatSignals.ROLL.register((player, start, direction) -> rolled(player));
        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> Cooldowns.send(handler.player));
        // A connection that breaks may say so on a thread of the network's.
        ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> server.execute(() -> left(handler.player)));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PLAYERS.clear();
            States.clear();
        });
    }

    private static void left(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        if (state != null && state.player == player) {
            PLAYERS.remove(player.getUUID());
            if (state.channel != null) state.channel.interrupt();
            // Leaving is no way around the price of a spell that was never released.
            if (state.phase == Phase.WAITING) {
                fizzle(state);
            }
        }
        States.endAll(player);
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

    static void channel(ServerPlayer player, Channel channel) {
        state(player).channel = channel;
    }

    static void finished(ServerPlayer player, Channel channel) {
        State state = PLAYERS.get(player.getUUID());
        if (state != null && state.channel == channel) state.channel = null;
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
     * @param page the spell, which has to be in the book in the hand
     */
    public static boolean begin(ServerPlayer player, int number, ResourceLocation page) {
        State state = state(player);
        Optional<MagicData.Known> spell =
                MagicItems.pages(player).contains(page)
                        ? MagicData.spell(player.registryAccess(), page)
                        : Optional.empty();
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
        state.begun = now(player);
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
        state.released = false;
        state.ready = ready(state, points.getLast().time());
        state.until = Math.max(now(player), state.ready) + MagicConfig.ticks(config.waitSeconds());
    }

    /**
     * When the spell may leave the hand. The times in a trace are only what the player's game says,
     * so a trace that comes sooner after its beginning than it says it took has to wait for the
     * rest, and so has one that no hand draws so fast. For an honest game that has passed already,
     * or nearly so if the connection made up for a delay, and the wait isn't noticed.
     */
    private static int ready(State state, int milliseconds) {
        double seconds =
                Math.max(milliseconds / 1000.0, state.spell.sigil().course().length() / HAND);
        int drawn = state.begun + (int) Math.ceil(seconds * 20);
        int rested = now(state.player) + Cooldowns.left(state.player, state.spell.id());
        return Math.max(drawn, rested);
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
            state.released = true;
            // The click that releases isn't the wand's next bolt too.
            state.boltAt = now(player) + Focus.interval(player, config);
            if (now(player) >= state.ready) {
                release(state);
            }
            return true;
        }
        if (ForceStaff.isForceStaff(player.getMainHandItem())) {
            int wait =
                    Math.max(state.boltAt - now(player), Cooldowns.left(player, ForceStaff.BURST));
            if (wait > 6) return false;
            state.boltAt = now(player) + Math.max(0, wait) + ForceStaff.INTERVAL;
            state.forceStaff().begin(player, state.boltAt - ForceStaff.INTERVAL);
            return true;
        }
        // A tick early is the connection's doing.
        if (now(player) < state.boltAt - 1) {
            return false;
        }
        state.boltAt = Math.max(now(player), state.boltAt) + Focus.interval(player, config);
        Shots.shoot(player, config);
        return true;
    }

    public static boolean canDefend(ServerPlayer player) {
        var forceStaff = state(player).forceStaff;
        return Release.mayCast(player)
                && !StaffPowers.channeling(player)
                && (forceStaff == null || forceStaff.canCancel(now(player)));
    }

    public static boolean skill(ServerPlayer player, int key) {
        if (!free(player)
                || player.isPassenger()
                || player.isFallFlying()
                || player.containerMenu != player.inventoryMenu
                || !MagicItems.holdsWand(player)
                || !ForceStaff.isForceStaff(player.getMainHandItem())
                || state(player).phase != Phase.IDLE) return false;
        if (key < 0 || key > 11) return false;
        var forceStaff = state(player).forceStaff();
        if (key >= 10) return !forceStaff.active() && StaffPowers.start(player, key == 10);
        if (key == 9) return !forceStaff.gathering(now(player)) && Prison.cast(player);
        if (!Blink.cast(player, key)) return false;
        forceStaff.interrupt();
        return true;
    }

    private static void release(State state) {
        state.phase = Phase.IDLE;
        Messages.send(state.player, new Messages.Ended(state.number));
        Source source = MagicItems.source(state.player, MagicConfig.get().strength(state.grade));
        if (!Release.cast(state.player, state.spell, source)) {
            fizzle(state);
        }
    }

    /** A roll calls the sigil off. A spell in the hand stays there. */
    private static void rolled(ServerPlayer player) {
        State state = state(player);
        if (state.forceStaff != null) state.forceStaff.interrupt();
        if (state.channel != null) state.channel.interrupt();
        if (state.phase == Phase.TRACING) {
            end(state);
        }
    }

    private static void tick(ServerPlayer player) {
        State state = PLAYERS.get(player.getUUID());
        if (ForceStaff.isForceStaff(player.getUseItem())) {
            state = state(player);
            state.forceStaff().tick(player, now(player));
        } else if (state != null && state.player == player && state.forceStaff != null) {
            state.forceStaff.tick(player, now(player));
        }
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
        } else if (state.phase == Phase.WAITING
                && state.released
                && now(player) >= state.ready
                && holds(state)
                && free(player)) {
            release(state);
        } else if (now(player) >= state.until
                || Held.is(player)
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
        return state.player.serverLevel() == state.level
                && MagicItems.pages(state.player).contains(state.spell.id());
    }

    private static boolean free(ServerPlayer player) {
        return !StaffPowers.channeling(player)
                && Release.mayCast(player)
                && !player.isUsingItem()
                && !Rolling.is(player);
    }

    private static int now(ServerPlayer player) {
        return player.server.getTickCount();
    }
}
