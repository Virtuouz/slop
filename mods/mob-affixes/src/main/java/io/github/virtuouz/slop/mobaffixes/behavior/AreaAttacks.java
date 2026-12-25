package io.github.virtuouz.slop.mobaffixes.behavior;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Attacks on a marked spot, and the warnings that go before them. */
final class AreaAttacks {
    private static final int WARNING_PULSE_TICKS = 5;

    // The area of a vanilla lightning bolt.
    static final double STRIKE_RADIUS = 3;
    private static final double STRIKE_HEIGHT = 9;

    private AreaAttacks() {}

    /** A sound now, and a ring around the danger area until the time is up. */
    static void warn(
            ServerLevel level,
            Vec3 spot,
            int ticks,
            ParticleOptions particle,
            double radius,
            SoundEvent sound) {
        level.playSound(null, spot.x, spot.y, spot.z, sound, SoundSource.HOSTILE, 1.5F, 1);
        for (int at = 0; at < ticks; at += WARNING_PULSE_TICKS) {
            Delayed.run(
                    level,
                    at,
                    () ->
                            Fx.warning(() -> {
                                ring(level, spot, particle, radius, 24);
                                Fx.particles(
                                        level,
                                        particle,
                                        spot.x,
                                        spot.y + 1,
                                        spot.z,
                                        8,
                                        0.2,
                                        0.8,
                                        0.2,
                                        0.02);
                            }));
        }
    }

    static void ring(
            ServerLevel level, Vec3 spot, ParticleOptions particle, double radius, int points) {
        Fx.ring(level, particle, spot.add(0, 0.2, 0), radius, points, 0);
    }

    /** Across the ground, from the edge of the mob's body to the edge of the target's. */
    static double gap(Mob mob, LivingEntity target) {
        return target.position().subtract(mob.position()).horizontalDistance()
                - (mob.getBbWidth() + target.getBbWidth()) / 2;
    }

    /** From the edge of the mob's body, which is wider on the higher tiers, to the target. */
    static double fromBody(Mob mob, LivingEntity target) {
        return mob.distanceTo(target) - mob.getBbWidth() / 2;
    }

    static boolean inReach(Mob mob, LivingEntity target, double reach) {
        return mob.getBoundingBox().inflate(reach, 1, reach).intersects(target.getBoundingBox());
    }

    /**
     * A melee hit, with the mob's own damage, that shields can block and that sets off its hit
     * keywords. For mobs whose own attack does nothing, such as creepers.
     *
     * @return whether it hurt
     */
    static boolean melee(Mob mob, LivingEntity target, double multiplier) {
        double damage = mob.getAttributeValue(Attributes.ATTACK_DAMAGE) * multiplier;
        if (!target.hurt(mob.damageSources().mobAttack(mob), (float) damage)) {
            return false;
        }
        // A larger body has further to push them out of.
        double strength = 0.6 * Math.max(1, Behaviors.growth(mob));
        target.knockback(strength, mob.getX() - target.getX(), mob.getZ() - target.getZ());
        mob.setLastHurtMob(target);
        return true;
    }

    /** A bolt for show only, so it can't start fires or change mobs, and our own damage. */
    static void strike(ServerLevel level, Vec3 spot, Mob caller, float damage) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        bolt.moveTo(spot);
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);

        AABB area =
                new AABB(spot, spot)
                        .inflate(STRIKE_RADIUS)
                        .expandTowards(0, STRIKE_HEIGHT - STRIKE_RADIUS, 0);
        Behaviors.withoutHits(() -> {
            for (LivingEntity victim :
                    level.getEntitiesOfClass(
                            LivingEntity.class,
                            area,
                            other -> other != caller && other.isAlive())) {
                if (Effects.canAffect(victim)
                        && victim.position().subtract(spot).horizontalDistance() <= STRIKE_RADIUS) {
                    victim.hurt(level.damageSources().lightningBolt(), damage);
                }
            }
        });
    }
}
