package io.github.virtuouz.slop.core.impl.trait;

import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Shadows that players have left behind, until each has struck once. */
final class Shadows {
    private static final double REACH = 3.5;
    // The cosine of how far to the side it still strikes.
    private static final double SIDE = 0.5;
    private static final int MOST_ENEMIES = 16;

    private record Shadow(
            ServerPlayer player,
            ServerLevel level,
            Vec3 place,
            Vec3 look,
            float damage,
            int color,
            Predicate<LivingEntity> foe,
            long at) {}

    private static final List<Shadow> WAITING = new ArrayList<>();

    private Shadows() {}

    static void leave(
            ServerPlayer player,
            Vec3 place,
            Vec3 look,
            double damage,
            int color,
            Predicate<LivingEntity> foe,
            long at) {
        Vec3 flat = look.multiply(1, 0, 1);
        if (flat.lengthSqr() < 1e-6) {
            return;
        }
        WAITING.add(
                new Shadow(
                        player,
                        player.serverLevel(),
                        place,
                        flat.normalize(),
                        (float) damage,
                        color,
                        foe,
                        at));
    }

    static void clear() {
        WAITING.clear();
    }

    static void tick(long now) {
        if (WAITING.isEmpty()) {
            return;
        }
        List<Shadow> due = new ArrayList<>();
        WAITING.removeIf(shadow -> {
            // It ends with whoever left it.
            if (shadow.player.isRemoved()
                    || !shadow.player.isAlive()
                    || shadow.player.serverLevel() != shadow.level) {
                return true;
            }
            if (now < shadow.at) {
                show(shadow);
                return false;
            }
            due.add(shadow);
            return true;
        });
        due.forEach(Shadows::strike);
    }

    private static void show(Shadow shadow) {
        shadow.level.sendParticles(
                dust(0x15121A, 1.6F),
                shadow.place.x,
                shadow.place.y + 0.95,
                shadow.place.z,
                9,
                0.14,
                0.45,
                0.14,
                0);
        shadow.level.sendParticles(
                dust(shadow.color, 0.6F),
                shadow.place.x,
                shadow.place.y + 0.95,
                shadow.place.z,
                2,
                0.22,
                0.5,
                0.22,
                0);
    }

    private static void strike(Shadow shadow) {
        ServerLevel level = shadow.level;
        Vec3 eyes = shadow.place.add(0, 1.4, 0);
        // The cut that is repeated, from its right to its left.
        Vec3 left = new Vec3(shadow.look.z, 0, -shadow.look.x);
        for (int i = -8; i <= 8; i++) {
            double turn = Math.toRadians(i * 7);
            Vec3 at =
                    eyes.add(shadow.look.scale(Math.cos(turn) * 2.4))
                            .add(left.scale(Math.sin(turn) * 2.4))
                            .add(0, -0.2 - i * 0.04, 0);
            level.sendParticles(dust(shadow.color, 0.9F), at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        level.playSound(
                null,
                eyes.x,
                eyes.y,
                eyes.z,
                SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS,
                0.6F,
                0.6F);
        List<LivingEntity> struck =
                level.getEntitiesOfClass(
                        LivingEntity.class,
                        AABB.ofSize(eyes, 2 * REACH + 2, 4, 2 * REACH + 2),
                        target -> reaches(shadow, eyes, target));
        struck.stream()
                .limit(MOST_ENEMIES)
                .forEach(target -> Traits.blow(shadow.player, target, shadow.damage));
    }

    private static boolean reaches(Shadow shadow, Vec3 eyes, LivingEntity target) {
        if (!target.isAlive() || !shadow.foe.test(target) || !Harm.allowed(shadow.player, target)) {
            return false;
        }
        AABB box = target.getBoundingBox();
        Vec3 near =
                new Vec3(
                        Math.clamp(eyes.x, box.minX, box.maxX),
                        Math.clamp(eyes.y, box.minY, box.maxY),
                        Math.clamp(eyes.z, box.minZ, box.maxZ));
        Vec3 to = box.getCenter().subtract(eyes).multiply(1, 0, 1);
        return near.distanceToSqr(eyes) <= REACH * REACH
                && (to.lengthSqr() < 0.25 || to.normalize().dot(shadow.look) >= SIDE)
                && shadow.level
                                .clip(
                                        new ClipContext(
                                                eyes,
                                                box.getCenter(),
                                                ClipContext.Block.COLLIDER,
                                                ClipContext.Fluid.NONE,
                                                target))
                                .getType()
                        == HitResult.Type.MISS;
    }

    static DustParticleOptions dust(int color, float size) {
        return new DustParticleOptions(
                new Vector3f(
                        (color >> 16 & 255) / 255F,
                        (color >> 8 & 255) / 255F,
                        (color & 255) / 255F),
                size);
    }
}
