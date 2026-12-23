package io.github.virtuouz.slop.mobaffixes.behavior;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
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
                    () -> {
                        for (int i = 0; i < 24; i++) {
                            double angle = Math.PI * 2 * i / 24;
                            level.sendParticles(
                                    particle,
                                    spot.x + Math.cos(angle) * radius,
                                    spot.y + 0.2,
                                    spot.z + Math.sin(angle) * radius,
                                    1,
                                    0,
                                    0,
                                    0,
                                    0);
                        }
                        level.sendParticles(
                                particle, spot.x, spot.y + 1, spot.z, 8, 0.2, 0.8, 0.2, 0.02);
                    });
        }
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
