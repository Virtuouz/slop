package io.github.virtuouz.slop.mobaffixes.behavior;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Directions for beams and projectiles. */
final class Aim {
    private static final int GROUND_SEARCH = 6;

    private Aim() {}

    /** Turns a direction toward another by at most this many degrees. Keeps its length. */
    static Vec3 turn(Vec3 from, Vec3 to, double degrees) {
        double length = from.length();
        Vec3 a = from.normalize();
        Vec3 b = to.normalize();
        double angle = Math.acos(Mth.clamp(a.dot(b), -1, 1));
        double most = Math.toRadians(degrees);
        if (angle <= most || length == 0) {
            return b.scale(length);
        }
        // Straight behind there is no shortest way, so go around level.
        Vec3 across = b.subtract(a.scale(a.dot(b)));
        across = across.lengthSqr() < 1.0E-8 ? Fx.side(a) : across.normalize();
        return a.scale(Math.cos(most)).add(across.scale(Math.sin(most))).scale(length);
    }

    /** Turns a direction sideways, to spread projectiles into a fan. */
    static Vec3 fan(Vec3 direction, double degrees) {
        return direction.yRot((float) Math.toRadians(degrees));
    }

    /** From a point to the middle of a target, with length 1. */
    static Vec3 at(Vec3 from, LivingEntity target) {
        return target.getBoundingBox().getCenter().subtract(from).normalize();
    }

    /**
     * A point on the mob's body that turns with it. The distances are meant for the size the boss's
     * moves were made at, and are grown here.
     *
     * @param up in blocks from its feet
     * @param right to its own right
     */
    static Vec3 point(Mob mob, double ahead, double up, double right) {
        Vec3 front = Vec3.directionFromRotation(0, mob.getYRot());
        double growth = Behaviors.growth(mob);
        return mob.position()
                .add(front.scale(ahead * growth))
                .add(Fx.side(front).scale(right * growth))
                .add(0, up * growth, 0);
    }

    /**
     * Like {@link #point}, but at the same height on a boss of any size, for what flies level from
     * there and would otherwise pass over heads.
     */
    static Vec3 lowPoint(Mob mob, double ahead, double up, double right) {
        Vec3 grown = point(mob, ahead, up, right);
        return new Vec3(grown.x, mob.getY() + up, grown.z);
    }

    /** Where a straight line first meets a block, or its end. */
    static Vec3 stop(Entity from, Vec3 start, Vec3 end) {
        return from.level().clip(clip(start, end, from)).getLocation();
    }

    static ClipContext clip(Vec3 from, Vec3 to, Entity entity) {
        return new ClipContext(
                from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity);
    }

    /** The ground under a point, or a little above it, for marks that follow the terrain. */
    static Vec3 ground(Entity entity, Vec3 at) {
        HitResult hit =
                entity.level()
                        .clip(clip(at.add(0, 1.5, 0), at.subtract(0, GROUND_SEARCH, 0), entity));
        return hit.getType() == HitResult.Type.MISS ? at : hit.getLocation();
    }
}
