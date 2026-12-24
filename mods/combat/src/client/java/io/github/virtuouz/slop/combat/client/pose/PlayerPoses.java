package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.net.ActionMessage;
import io.github.virtuouz.slop.combat.impl.pose.Frame;
import io.github.virtuouz.slop.combat.impl.pose.GuardPose;
import io.github.virtuouz.slop.combat.impl.pose.SwingPose;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/**
 * What every player in sight is doing with their weapon, as far as this game knows: the own
 * player's from its keys, the others' from the server.
 */
public final class PlayerPoses {
    /** How long a pressed key takes to draw the weapon back for a light attack, in ticks. */
    private static final double PRESS = 2;

    /** How long one movement takes to turn into the next, in ticks. */
    private static final double BLEND = 2;

    private static final Map<Integer, State> PLAYERS = new HashMap<>();
    private static long ticks;

    private PlayerPoses() {}

    /** Whether a weapon's block is up. */
    public enum Guarding {
        DOWN,
        UP,
        /** It just stopped a hit perfectly. */
        PERFECT
    }

    /**
     * One player's pose at one moment.
     *
     * @param frame the weapon and arms, or null for the game's own
     * @param twoHanded whether both hands hold the weapon
     * @param roll how far a roll is, 0 to 1, or -1 without one
     * @param rollX the roll's direction in the world, with {@code rollZ}
     * @param flash how bright a perfect block's flash is, 0 to 1
     */
    public record Shown(
            @Nullable Frame frame,
            boolean twoHanded,
            double roll,
            double rollX,
            double rollZ,
            double flash) {}

    private static final class State {
        @Nullable SwingPose swing;
        long swingStart;
        double ready;
        @Nullable Frame from;
        @Nullable SwingPose press;
        @Nullable SwingPose hold;
        long holdStart;
        double holdTicks;
        boolean guard;
        long guardStart;
        long guardEnd = Long.MIN_VALUE / 2;
        long perfectAt = Long.MIN_VALUE / 2;
        @Nullable Item weapon;
        boolean twoHanded;
        long rollStart;
        double rollTicks;
        double rollX;
        double rollZ;
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player != null && !client.isPaused()) {
                ticks++;
            }
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> PLAYERS.clear());
        ClientPlayNetworking.registerGlobalReceiver(
                ActionMessage.TYPE, (message, context) -> seen(context.client(), message));
    }

    private static void seen(Minecraft client, ActionMessage message) {
        if (client.level == null
                || !(client.level.getEntity(message.entity()) instanceof Player p)) {
            return;
        }
        if (message.kind() == ActionMessage.PERFECT) {
            guard(p, Guarding.PERFECT, twoHanded(p));
            return;
        }
        if (message.kind() == ActionMessage.BLOCK) {
            guard(p, message.step() > 0 ? Guarding.UP : Guarding.DOWN, twoHanded(p));
            return;
        }
        if (message.kind() == ActionMessage.ROLL) {
            roll(p, message.x(), message.z(), message.length());
            return;
        }
        Movesets.of(client.level.registryAccess(), p.getMainHandItem())
                .ifPresent(found -> {
                    var moveset = found.moveset();
                    boolean heavy = message.kind() == ActionMessage.HEAVY;
                    if (heavy && moveset.heavy().isEmpty()) {
                        return;
                    }
                    Attack attack =
                            heavy
                                    ? moveset.heavy().get()
                                    : moveset.light()
                                            .get(
                                                    Math.floorMod(
                                                            message.step(),
                                                            moveset.light().size()));
                    swing(p, attack, message.step(), heavy, message.length(), moveset.twoHanded());
                });
    }

    private static boolean twoHanded(Player player) {
        return Movesets.of(player.level().registryAccess(), player.getMainHandItem())
                .map(found -> found.moveset().twoHanded())
                .orElse(false);
    }

    private static State state(Player player) {
        State state = PLAYERS.computeIfAbsent(player.getId(), id -> new State());
        state.weapon = player.getMainHandItem().getItem();
        return state;
    }

    /** A swing begins now. */
    public static void swing(
            Player player,
            Attack attack,
            int step,
            boolean heavy,
            double length,
            boolean twoHanded) {
        Shown before = of(player, 0);
        State state = state(player);
        state.twoHanded = twoHanded;
        state.from = before == null ? null : before.frame();
        // A held key has drawn the weapon back already: the strike goes on from there.
        state.ready = state.press == null ? 0 : heavy ? 1 : SwingPose.back(pressed(state, ticks));
        state.press = null;
        state.hold = null;
        state.swing = SwingPose.of(attack, step, heavy, length, twoHanded).orElse(null);
        state.swingStart = ticks;
    }

    /** The running swing turned out to be another attack of the combo, or to take longer. */
    public static void correct(
            Player player,
            Attack attack,
            int step,
            boolean heavy,
            double length,
            boolean twoHanded) {
        State state = PLAYERS.get(player.getId());
        if (state != null && state.swing != null) {
            state.swing = SwingPose.of(attack, step, heavy, length, twoHanded).orElse(null);
        }
    }

    /** The running swing is over before its time. */
    public static void cancel(Player player) {
        State state = PLAYERS.get(player.getId());
        if (state != null) {
            state.swing = null;
            state.press = null;
            state.hold = null;
        }
    }

    /**
     * The attack key is down and may become a light or a heavy attack: the weapon goes back for the
     * light one at once, and on into the heavy one, fully after {@code holdTicks}. Called every
     * tick while it is down.
     */
    public static void hold(
            Player player,
            @Nullable SwingPose light,
            @Nullable SwingPose heavy,
            double holdTicks,
            boolean both) {
        State state = state(player);
        if (state.press == null) {
            state.holdStart = ticks;
        }
        state.twoHanded = both;
        state.holdTicks = holdTicks;
        state.press = light;
        state.hold = heavy;
    }

    /** The attack key is no longer waiting to become an attack. */
    public static void release(Player player) {
        State state = PLAYERS.get(player.getId());
        if (state != null) {
            state.press = null;
            state.hold = null;
        }
    }

    /** How far a pressed key has drawn the weapon back for the light attack, 0 to 1. */
    private static double pressed(State state, double now) {
        // Some of it shows in the very tick of the press.
        return Math.clamp((now - state.holdStart + 1) / PRESS, 0.0, 1.0);
    }

    /** The pose of a held key. */
    private static Frame held(State state, SwingPose press, double now) {
        Frame frame = press.ready(pressed(state, now));
        double longer = now - state.holdStart - PRESS;
        if (state.hold == null || longer <= 0) {
            return frame;
        }
        // The swing starts a tick before holdTicks have passed on this clock.
        double part = Math.clamp(longer / Math.max(1, state.holdTicks - 1 - PRESS), 0.0, 1.0);
        return frame.toward(state.hold.ready(part), Math.clamp(longer / 2, 0.0, 1.0));
    }

    /** A roll begins now, toward {@code x, z}. */
    public static void roll(Player player, double x, double z, double length) {
        State state = state(player);
        state.swing = null;
        state.press = null;
        state.hold = null;
        state.rollStart = ticks;
        state.rollTicks = length;
        state.rollX = x;
        state.rollZ = z;
    }

    /** The server didn't allow the roll. */
    public static void stopRoll(Player player) {
        State state = PLAYERS.get(player.getId());
        if (state != null) {
            state.rollTicks = 0;
        }
    }

    /**
     * Shows a weapon's block: call it whenever a player's block goes up, down or stops a hit
     * perfectly.
     */
    public static void guard(Player player, Guarding guarding, boolean twoHanded) {
        State state = state(player);
        switch (guarding) {
            case UP -> {
                if (!state.guard) {
                    state.guardStart = ticks;
                }
                state.guard = true;
                state.twoHanded = twoHanded;
            }
            case DOWN -> {
                if (state.guard) {
                    state.guardEnd = ticks;
                }
                state.guard = false;
            }
            case PERFECT -> state.perfectAt = ticks;
        }
    }

    /** The player's pose now, or null where the game's own pose is all there is. */
    @Nullable
    public static Shown of(Player player, float partialTick) {
        State state = PLAYERS.get(player.getId());
        if (state == null) {
            return null;
        }
        if (!player.isAlive() || player.isSleeping()) {
            PLAYERS.remove(player.getId());
            return null;
        }
        double now = ticks + partialTick;
        double roll = state.rollTicks > 0 ? (now - state.rollStart) / state.rollTicks : -1;
        if (roll >= 1) {
            state.rollTicks = 0;
            roll = -1;
        }
        // Another item in hand: what was done with the last one is over.
        boolean same = player.getMainHandItem().getItem() == state.weapon;
        if (!same) {
            state.swing = null;
            state.press = null;
            state.hold = null;
            state.guard = false;
        }
        Frame frame = null;
        double flash = 0;
        if (state.guard) {
            double since = now - state.perfectAt;
            frame = GuardPose.at(now - state.guardStart, since);
            flash = since >= 0 && since < GuardPose.FLASH ? 1 - since / GuardPose.FLASH : 0;
        } else if (state.swing != null && now - state.swingStart < state.swing.length()) {
            double t = Math.max(0, now - state.swingStart);
            frame = state.swing.at(t, state.ready);
            // What was shown before turns into the swing, at the latest by its hit.
            double blend = Math.min(BLEND, state.swing.hit());
            if (state.from != null && t < blend) {
                frame = state.from.toward(frame, t / blend);
            }
            // A key pressed during the swing shows once the hit is over.
            double after = t - state.swing.hit() - 3;
            if (state.press != null && after > 0) {
                frame = frame.toward(held(state, state.press, now), Math.clamp(after / 2, 0, 1));
            }
        } else {
            state.swing = null;
            // Lowering takes as long as raising.
            double lowered = (now - state.guardEnd) / BLEND;
            if (same && lowered < 1) {
                frame = GuardPose.at(BLEND, -1).weighted(1 - lowered);
            }
        }
        if (frame == null && state.press != null) {
            frame = held(state, state.press, now);
        }
        return frame == null && roll < 0
                ? null
                : new Shown(frame, state.twoHanded, roll, state.rollX, state.rollZ, flash);
    }
}
