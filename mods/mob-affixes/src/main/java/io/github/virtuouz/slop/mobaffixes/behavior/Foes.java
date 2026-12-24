package io.github.virtuouz.slop.mobaffixes.behavior;

import java.util.List;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Whom a miniboss's moves may hurt: players and its target, not the other monsters around. */
final class Foes {
    private Foes() {}

    static boolean isFoe(Mob mob, LivingEntity other) {
        return other != mob
                && Effects.canAffect(other)
                && (other == mob.getTarget() || other instanceof Player);
    }

    static List<LivingEntity> in(Mob mob, AABB area) {
        return mob.level().getEntitiesOfClass(LivingEntity.class, area, other -> isFoe(mob, other));
    }

    /** Those whose feet are in an upright cylinder that starts a block below its center. */
    static List<LivingEntity> within(Mob mob, Vec3 center, double radius, double height) {
        AABB area =
                new AABB(
                        center.x - radius,
                        center.y - 1,
                        center.z - radius,
                        center.x + radius,
                        center.y + height,
                        center.z + radius);
        return in(mob, area).stream()
                .filter(foe -> foe.position().subtract(center).horizontalDistance() <= radius)
                .toList();
    }

    /**
     * Damage that isn't a melee hit. Armor and Projectile Protection help against it, and a shield
     * held toward the mob blocks it. The tier's bonus for ranged damage is added.
     *
     * @param damage before the tier's bonus
     * @param isHit whether it sets off the mob's hit keywords, such as Venomous. For single hits,
     *     not for something that hurts again and again.
     * @return whether it hurt
     */
    static boolean hurt(Mob mob, LivingEntity victim, double damage, boolean isHit) {
        DamageSource source = mob.damageSources().mobProjectile(mob, mob);
        boolean[] hurt = {false};
        if (isHit) {
            hurt[0] = victim.hurt(source, (float) damage);
        } else {
            Behaviors.withoutHits(() -> hurt[0] = victim.hurt(source, (float) damage));
        }
        return hurt[0];
    }

    /** Pushes it away from a point, or toward it if the strength is negative. */
    static void push(LivingEntity victim, Vec3 from, double strength, double lift) {
        Vec3 way = victim.position().subtract(from).multiply(1, 0, 1).normalize();
        victim.push(way.x * strength, lift, way.z * strength);
        victim.hurtMarked = true; // or players' own games don't move them
    }
}
