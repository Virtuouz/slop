package io.github.virtuouz.slop.armor.impl.effect;

import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Whom an effect that reaches around itself reaches. */
final class Foes {
    private Foes() {}

    /**
     * Hostile mobs, whatever is after this player, and whoever just hit them. Never other
     * bystanders, and nobody the player may not harm.
     */
    static List<LivingEntity> near(
            ServerPlayer owner,
            Level level,
            Vec3 center,
            double radius,
            Optional<LivingEntity> attacker) {
        return level.getEntitiesOfClass(
                LivingEntity.class,
                AABB.ofSize(center, radius * 2, radius * 2, radius * 2),
                other ->
                        other.isAlive()
                                && closest(other, center).distanceToSqr(center) <= radius * radius
                                && (other instanceof Enemy
                                        || other instanceof Mob mob && mob.getTarget() == owner
                                        || attacker.filter(a -> a == other).isPresent())
                                && Effects.mayHarm(owner, other));
    }

    /** A giant is reached at its edge, not only at its middle. */
    private static Vec3 closest(LivingEntity other, Vec3 center) {
        AABB box = other.getBoundingBox();
        return new Vec3(
                Math.clamp(center.x, box.minX, box.maxX),
                Math.clamp(center.y, box.minY, box.maxY),
                Math.clamp(center.z, box.minZ, box.maxZ));
    }
}
