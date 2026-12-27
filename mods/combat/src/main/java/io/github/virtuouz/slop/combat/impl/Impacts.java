package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.PoseHint.Style;
import io.github.virtuouz.slop.combat.impl.net.ImpactMessage;
import io.github.virtuouz.slop.combat.impl.net.ImpactMessage.Reaction;
import io.github.virtuouz.slop.combat.impl.pose.SwingPose;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * How a hit shows on the enemy. The server chooses it, as only it knows the damage. It also keeps
 * an enemy that only sways on its feet.
 */
final class Impacts {
    // What a hit does that shows at its strongest: a crafted netherite hammer's heavy attack.
    private static final double STRONGEST = 21;
    private static final double HEAVY = 0.24;
    private static final double LEAST = 0.12;
    // How far to the side a sweep pushes, in degrees, and how steeply a chop comes down.
    private static final double ACROSS = 52;
    private static final double DOWN = 78;
    // What is left of the speed after each tick in the air, and how many ticks vanilla's hop takes
    // after the first, which still counts as on the ground.
    private static final double AIR = 0.91;
    private static final int HOP = 10;

    private Impacts() {}

    /**
     * How a swing comes.
     *
     * @param pose its movement, or null for the game's own swing
     * @param hand 1 if the right hand strikes, -1 for the left one and 0 for both
     */
    record Aim(float yaw, float pitch, @Nullable SwingPose pose, int hand) {
        private boolean chops() {
            return pose != null && (pose.style() == Style.OVERHEAD || pose.style() == Style.SLAM);
        }

        private boolean thrusts() {
            return pose != null && pose.style() == Style.THRUST;
        }

        /** Which way it pushes, in radians. */
        double angle() {
            double across = pose == null || chops() || thrusts() ? 0 : hand * pose.side() * ACROSS;
            return Math.toRadians(yaw - across);
        }

        /** 1 for straight down, -1 for straight up. */
        double tilt() {
            double slope =
                    pose == null || thrusts() ? 0 : chops() ? DOWN : hand == 0 ? 0 : pose.tilt();
            return Math.sin(Math.toRadians(Math.clamp(pitch + slope, -90, 90)));
        }

        /** How hard it is, from 0 to 1. */
        double power(float damage) {
            double heavy = pose != null && pose.heavy() ? HEAVY : 0;
            return Math.clamp(damage / STRONGEST + heavy, LEAST, 1);
        }
    }

    static Reaction reaction(double force, double tilt) {
        if (force <= 0) return Reaction.NONE;
        if (force < .33) return Reaction.FLINCH;
        if (tilt < -.3 && force >= .42) return Reaction.LIFT;
        if (force < .65) return Reaction.STAGGER;
        return tilt > .6 ? Reaction.DUCK : Reaction.THROW;
    }

    private static Reaction reaction(LivingEntity target, float damage, Aim aim) {
        return reaction(force(target, damage, aim), aim.tilt());
    }

    /** What the target's knockback resistance leaves of the hit, or 0 if it doesn't react. */
    private static double force(LivingEntity target, float damage, Aim aim) {
        boolean reacts =
                target instanceof Mob
                        && target.isAlive()
                        && !target.isPassenger()
                        && target.getType() != EntityType.ENDER_DRAGON
                        && !target.getType().is(StaggerBars.STAGGERABLE)
                        && !Immovable.is(target);
        return reacts
                ? aim.power(damage)
                        * (1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE))
                : 0;
    }

    /** Whether a hit only makes the target sway, so that its feet stay on the ground. */
    static boolean keepsFooting(LivingEntity target, float damage, Aim aim) {
        return target.onGround()
                && !target.isInLiquid()
                && switch (reaction(target, damage, aim)) {
                    case FLINCH, STAGGER, DUCK -> true;
                    case NONE, THROW, LIFT -> false;
                };
    }

    /**
     * What a push without the hop has to be stronger by to go as far.
     *
     * @param friction the ground's, 0.6 for most blocks
     */
    static double slide(double friction) {
        double ground = friction * AIR;
        double hop = 1;
        double speed = ground;
        for (int tick = 0; tick < HOP; tick++) {
            hop += speed;
            speed *= AIR;
        }
        hop += speed / (1 - ground);
        return Math.max(1, hop * (1 - ground));
    }

    /** Vanilla's push {@code after} it, without the hop. */
    static Vec3 grounded(LivingEntity target, Vec3 after) {
        double friction = target.level().getBlockState(target.getOnPos()).getBlock().getFriction();
        double slide = slide(friction);
        return new Vec3(after.x * slide, target.getDeltaMovement().y, after.z * slide);
    }

    /** Tells everybody near. */
    static void send(ServerPlayer player, int number, LivingEntity target, float damage, Aim aim) {
        double force = force(target, damage, aim);
        double angle = aim.angle();
        var message =
                new ImpactMessage(
                        player.getId(),
                        number,
                        target.getId(),
                        reaction(force, aim.tilt()),
                        (float) -Math.sin(angle),
                        (float) Math.cos(angle),
                        (float) aim.tilt(),
                        // Sparks fly from what doesn't move too.
                        (float) (force > 0 ? force : aim.power(damage)));
        send(player, message);
        for (ServerPlayer watcher : PlayerLookup.tracking(target)) {
            if (watcher != player) send(watcher, message);
        }
    }

    private static void send(ServerPlayer watcher, ImpactMessage message) {
        if (ServerPlayNetworking.canSend(watcher, ImpactMessage.TYPE)) {
            ServerPlayNetworking.send(watcher, message);
        }
    }
}
