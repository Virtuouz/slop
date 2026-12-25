package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Hand;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.net.ActionMessage;
import io.github.virtuouz.slop.combat.impl.pose.Frame;
import io.github.virtuouz.slop.combat.impl.pose.GuardPose;
import io.github.virtuouz.slop.combat.impl.pose.HandPose;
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
    /**
     * The game's own arm swing takes 6 ticks and is drawn up to 2 late, and a hit may be part of
     * one.
     */
    private static final double ARM = 9;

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
     * @param frame the weapon and arms, or null for the game's own; early in a roll, what is left
     *     of the movement before it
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

    private static final class State {
        final HandPose main = new HandPose();
        final HandPose off = new HandPose();
        long holdStart = -1;
        // Until when the game's own arm swing, which goes with ours, stays out of sight.
        double armUntil;
        boolean guard;
        long guardStart;
        long guardEnd = Long.MIN_VALUE / 2;
        // What the guard looked like when it went down.
        @Nullable Frame lowered;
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
            state.main.stop(ticks);
            state.off.stop(ticks);
            state.guard = false;
        } else if (player.getOffhandItem().getItem() != state.offWeapon) {
            state.off.stop(ticks);
            state.paired = false;
        }
    }

    private static List<HandPose> hands(State state, Hand hand) {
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
        for (HandPose one : hands(state, hand)) {
            one.swing(
                    ticks,
                    before == null ? null : one == state.main ? before.frame() : before.off(),
                    pose,
                    heavy);
        }
        state.holdStart = -1;
        for (HandPose one : hands(state, Hand.BOTH)) {
            one.release(ticks);
        }
        // A light attack swings the game's arm as it begins, a heavy one as it hits.
        state.armUntil = pose == null ? 0 : ticks + (heavy ? pose.hit() : 0) + ARM;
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
        HandPose running =
                state.off.swinging(ticks)
                                && (!state.main.swinging(ticks)
                                        || state.off.swingStart() > state.main.swingStart())
                        ? state.off
                        : state.main;
        if (!running.swinging(ticks)) {
            return;
        }
        SwingPose pose = SwingPose.of(attack, step, heavy, length, twoHanded).orElse(null);
        double start = running.swingStart();
        List<HandPose> hands = hands(state, hand);
        if (!hands.contains(running)) {
            running.stop(ticks);
        }
        for (HandPose one : hands) {
            one.correct(ticks, start, pose);
        }
    }

    /** The running swing is over before its time. */
    public static void cancel(Player player) {
        State state = PLAYERS.get(player.getId());
        if (state != null) {
            state.main.stop(ticks);
            state.off.stop(ticks);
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
        if (state.holdStart < 0) {
            state.holdStart = ticks;
        }
        state.twoHanded = both;
        List<HandPose> lights = hands(state, lightHand);
        List<HandPose> heavies = hands(state, heavyHand);
        for (HandPose one : hands(state, Hand.BOTH)) {
            one.hold(
                    ticks,
                    state.holdStart,
                    lights.contains(one) ? light : null,
                    heavies.contains(one) ? heavy : null,
                    holdTicks);
        }
    }

    /** The attack key is no longer waiting to become an attack. */
    public static void release(Player player) {
        State state = PLAYERS.get(player.getId());
        if (state != null) {
            state.holdStart = -1;
            state.main.release(ticks);
            state.off.release(ticks);
        }
    }

    /**
     * Whether the game's own arm swing is to stay out of sight, because the player's pose is what
     * it belongs to.
     */
    public static boolean hidesArm(Player player) {
        State state = PLAYERS.get(player.getId());
        return state != null
                && (ticks < state.armUntil
                        || state.main.swinging(ticks)
                        || state.off.swinging(ticks));
    }

    /** A roll begins now, toward {@code x, z}. */
    public static void roll(Player player, double x, double z, double length) {
        State state = state(player);
        state.main.stop(ticks);
        state.off.stop(ticks);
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
                    state.lowered = GuardPose.at(ticks - state.guardStart, ticks - state.perfectAt);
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
            frame = state.main.at(now);
            off = state.off.at(now);
            // Lowering takes as long as raising.
            double lowered = (now - state.guardEnd) / HandPose.BLEND;
            if (frame == null && same && state.lowered != null && lowered < 1) {
                frame = state.lowered.weighted(state.lowered.weight() * (1 - lowered));
                off = state.paired && off == null ? frame : off;
            }
        }
        return frame == null && off == null && roll < 0
                ? null
                : new Shown(frame, off, state.twoHanded, roll, state.rollX, state.rollZ, flash);
    }
}
