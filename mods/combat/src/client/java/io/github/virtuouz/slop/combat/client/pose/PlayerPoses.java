package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Hand;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.net.ActionMessage;
import io.github.virtuouz.slop.combat.impl.pose.Frame;
import io.github.virtuouz.slop.combat.impl.pose.GuardPose;
import io.github.virtuouz.slop.combat.impl.pose.SwingPose;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
     * @param off the other hand's own weapon and arm, where a pair's is posed
     * @param roll how far a roll is, 0 to 1, or -1 without one
     * @param rollX the roll's direction in the world, with {@code rollZ}
     * @param flash how bright a perfect block's flash is, 0 to 1
     */
    public record Shown(
            @Nullable Frame frame,
            @Nullable Frame off,
            boolean twoHanded,
            double roll,
            double rollX,
            double rollZ,
            double flash) {}

    /** What one hand is doing. */
    private static final class Track {
        @Nullable SwingPose swing;
        long swingStart;
        double ready;
        @Nullable Frame from;
        @Nullable SwingPose press;
        @Nullable SwingPose hold;

        void clear() {
            swing = null;
            press = null;
            hold = null;
        }
    }

    private static final class State {
        final Track main = new Track();
        final Track off = new Track();
        long holdStart;
        double holdTicks;
        boolean guard;
        long guardStart;
        long guardEnd = Long.MIN_VALUE / 2;
        long perfectAt = Long.MIN_VALUE / 2;
        @Nullable Item weapon;
        @Nullable Item offWeapon;
        boolean twoHanded;
        // Whether the guard is up with both weapons of a pair.
        boolean paired;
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
        Optional<DualWielding.Pair> pair = DualWielding.of(p);
        pair.map(DualWielding.Pair::weapon)
                .or(() -> Movesets.of(client.level.registryAccess(), p.getMainHandItem()))
                .ifPresent(found -> {
                    var moveset = found.moveset();
                    boolean heavy = message.kind() == ActionMessage.HEAVY;
                    if (heavy && moveset.heavy().isEmpty()) {
                        return;
                    }
                    int step = message.step();
                    Attack attack =
                            heavy
                                    ? moveset.heavy().get()
                                    : moveset.light()
                                            .get(Math.floorMod(step, moveset.light().size()));
                    swing(
                            p,
                            pair.map(both -> both.hand(step, heavy)).orElse(Hand.MAIN),
                            attack,
                            pair.map(both -> both.handStep(step, heavy)).orElse(step),
                            heavy,
                            message.length(),
                            moveset.twoHanded());
                });
    }

    private static boolean twoHanded(Player player) {
        return DualWielding.of(player).isEmpty()
                && Movesets.of(player.level().registryAccess(), player.getMainHandItem())
                        .map(found -> found.moveset().twoHanded())
                        .orElse(false);
    }

    private static State state(Player player) {
        State state = PLAYERS.computeIfAbsent(player.getId(), id -> new State());
        forgetChanged(player, state);
        state.weapon = player.getMainHandItem().getItem();
        state.offWeapon = player.getOffhandItem().getItem();
        return state;
    }

    // Another item in a hand: what was done with the last one is over.
    private static void forgetChanged(Player player, State state) {
        if (player.getMainHandItem().getItem() != state.weapon) {
            state.main.clear();
            state.off.clear();
            state.guard = false;
        } else if (player.getOffhandItem().getItem() != state.offWeapon) {
            state.off.clear();
            state.paired = false;
        }
    }

    private static List<Track> tracks(State state, Hand hand) {
        return switch (hand) {
            case MAIN -> List.of(state.main);
            case OFF -> List.of(state.off);
            case BOTH -> List.of(state.main, state.off);
        };
    }

    /**
     * A swing begins now.
     *
     * @param hand the hand that strikes
     * @param step the attack's place among those of that hand
     */
    public static void swing(
            Player player,
            Hand hand,
            Attack attack,
            int step,
            boolean heavy,
            double length,
            boolean twoHanded) {
        Shown before = of(player, 0);
        State state = state(player);
        state.twoHanded = twoHanded;
        SwingPose pose = SwingPose.of(attack, step, heavy, length, twoHanded).orElse(null);
        for (Track track : tracks(state, hand)) {
            track.from =
                    before == null ? null : track == state.main ? before.frame() : before.off();
            // A held key has drawn the weapon back already: the strike goes on from there.
            track.ready =
                    track.press != null
                            ? heavy ? 1 : SwingPose.back(pressed(state, ticks))
                            : track.hold != null && heavy ? 1 : 0;
            track.swing = pose;
            track.swingStart = ticks;
        }
        state.main.press = null;
        state.main.hold = null;
        state.off.press = null;
        state.off.hold = null;
    }

    /** The running swing turned out to be another attack of the combo, or to take longer. */
    public static void correct(
            Player player,
            Hand hand,
            Attack attack,
            int step,
            boolean heavy,
            double length,
            boolean twoHanded) {
        State state = PLAYERS.get(player.getId());
        if (state == null) {
            return;
        }
        // The one that started last is the one corrected. The server may give it the other hand.
        Track running =
                state.off.swing != null
                                && (state.main.swing == null
                                        || state.off.swingStart > state.main.swingStart)
                        ? state.off
                        : state.main;
        if (running.swing == null) {
            return;
        }
        SwingPose pose = SwingPose.of(attack, step, heavy, length, twoHanded).orElse(null);
        long start = running.swingStart;
        List<Track> tracks = tracks(state, hand);
        if (!tracks.contains(running)) {
            running.swing = null;
        }
        for (Track track : tracks) {
            track.swing = pose;
            track.swingStart = start;
        }
    }

    /** The running swing is over before its time. */
    public static void cancel(Player player) {
        State state = PLAYERS.get(player.getId());
        if (state != null) {
            state.main.clear();
            state.off.clear();
        }
    }

    /**
     * The attack key is down and may become a light or a heavy attack: the weapon goes back for the
     * light one at once, and on into the heavy one, fully after {@code holdTicks}. Called every
     * tick while it is down.
     *
     * @param lightHand the hand that would strike the light attack
     * @param heavyHand the hands that would strike the heavy one
     */
    public static void hold(
            Player player,
            Hand lightHand,
            @Nullable SwingPose light,
            Hand heavyHand,
            @Nullable SwingPose heavy,
            double holdTicks,
            boolean both) {
        State state = state(player);
        List<Track> lights = tracks(state, lightHand);
        if (state.main.press == null && state.off.press == null) {
            state.holdStart = ticks;
        }
        state.twoHanded = both;
        state.holdTicks = holdTicks;
        for (Track track : tracks(state, Hand.BOTH)) {
            track.press = lights.contains(track) ? light : null;
            track.hold = tracks(state, heavyHand).contains(track) ? heavy : null;
        }
    }

    /** The attack key is no longer waiting to become an attack. */
    public static void release(Player player) {
        State state = PLAYERS.get(player.getId());
        if (state != null) {
            state.main.press = null;
            state.main.hold = null;
            state.off.press = null;
            state.off.hold = null;
        }
    }

    /** How far a pressed key has drawn the weapon back for the light attack, 0 to 1. */
    private static double pressed(State state, double now) {
        // Some of it shows in the very tick of the press.
        return Math.clamp((now - state.holdStart + 1) / PRESS, 0.0, 1.0);
    }

    /** The pose of a held key, or null for a hand that only a heavy attack would move. */
    @Nullable
    private static Frame held(State state, Track track, double now) {
        Frame frame = track.press == null ? null : track.press.ready(pressed(state, now));
        double longer = now - state.holdStart - PRESS;
        if (track.hold == null || longer <= 0) {
            return frame;
        }
        // The swing starts a tick before holdTicks have passed on this clock.
        double part = Math.clamp(longer / Math.max(1, state.holdTicks - 1 - PRESS), 0.0, 1.0);
        Frame heavy = track.hold.ready(part);
        double turned = Math.clamp(longer / 2, 0.0, 1.0);
        return frame == null ? heavy.weighted(turned) : frame.toward(heavy, turned);
    }

    /** What a hand's swing and key show, or null for neither. */
    @Nullable
    private static Frame moved(State state, Track track, double now) {
        Frame frame = null;
        if (track.swing != null && now - track.swingStart < track.swing.length()) {
            double t = Math.max(0, now - track.swingStart);
            frame = track.swing.at(t, track.ready);
            // What was shown before turns into the swing, at the latest by its hit.
            double blend = Math.min(BLEND, track.swing.hit());
            if (track.from != null && t < blend) {
                frame = track.from.toward(frame, t / blend);
            }
            // A key pressed during the swing shows once the hit is over.
            double after = t - track.swing.hit() - 3;
            if (track.press != null && after > 0) {
                Frame held = held(state, track, now);
                frame = frame.toward(held, Math.clamp(after / 2, 0, 1));
            }
        } else {
            track.swing = null;
        }
        if (frame == null && (track.press != null || track.hold != null)) {
            frame = held(state, track, now);
        }
        return frame;
    }

    /** A roll begins now, toward {@code x, z}. */
    public static void roll(Player player, double x, double z, double length) {
        State state = state(player);
        state.main.clear();
        state.off.clear();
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
        boolean paired = DualWielding.of(player).isPresent();
        switch (guarding) {
            case UP -> {
                if (!state.guard) {
                    state.guardStart = ticks;
                }
                state.guard = true;
                state.twoHanded = twoHanded;
                state.paired = paired;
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
        boolean same = player.getMainHandItem().getItem() == state.weapon;
        forgetChanged(player, state);
        Frame frame = null;
        Frame off = null;
        double flash = 0;
        if (state.guard) {
            double since = now - state.perfectAt;
            frame = GuardPose.at(now - state.guardStart, since);
            off = state.paired ? frame : null;
            flash = since >= 0 && since < GuardPose.FLASH ? 1 - since / GuardPose.FLASH : 0;
        } else {
            frame = moved(state, state.main, now);
            off = moved(state, state.off, now);
            // Lowering takes as long as raising.
            double lowered = (now - state.guardEnd) / BLEND;
            if (frame == null && same && lowered < 1) {
                frame = GuardPose.at(BLEND, -1).weighted(1 - lowered);
                off = state.paired && off == null ? frame : off;
            }
        }
        return frame == null && off == null && roll < 0
                ? null
                : new Shown(frame, off, state.twoHanded, roll, state.rollX, state.rollZ, flash);
    }
}
