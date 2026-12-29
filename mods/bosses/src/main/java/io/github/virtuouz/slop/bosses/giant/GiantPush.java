package io.github.virtuouz.slop.bosses.giant;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Lets nobody stay inside her hand or arm. They are pushed out toward the middle of the island,
 * never toward its edge, and whoever has no room there is left alone. A player's own game does it
 * for that player, as it decides where they are; the server does it for creatures.
 */
public final class GiantPush {
    private static final double SPEED = 0.42;
    // Let in this far, so that who only brushes against her isn't moved.
    private static final double GIVES = 1.5;
    private static final int DROP = 4;

    private GiantPush() {}

    /** Whether she pushes at all now. While her fingers sweep, they hit instead. */
    public static boolean pushes(GiantMotion motion) {
        return motion.move() != GiantMove.DEATH
                && !(motion.move() == GiantMove.SWEEP
                        && motion.part() == GiantMove.SWEEP.part("sweep"));
    }

    /**
     * Moves an entity a step if it is inside her.
     *
     * @return whether it moved
     */
    public static boolean push(GiantBody body, Vec3 middle, Entity entity) {
        if (entity.noPhysics || entity.isPassenger()) {
            return false;
        }
        AABB box = entity.getBoundingBox();
        AABB from = box.move(middle.reverse());
        for (int arm = 0; arm < 2; arm++) {
            if (GiantReach.inside(body, arm, from, GIVES)) {
                return step(entity, box, middle);
            }
        }
        return false;
    }

    private static boolean step(Entity entity, AABB box, Vec3 middle) {
        Vec3 way = middle.subtract(entity.position()).multiply(1, 0, 1);
        if (way.lengthSqr() < 1) {
            return false;
        }
        Vec3 step = way.normalize().scale(SPEED);
        Level level = entity.level();
        if (!level.noBlockCollision(entity, box.move(step))) {
            // A step up is fine, a wall isn't.
            step = step.add(0, 1.05, 0);
            if (!level.noBlockCollision(entity, box.move(step))
                    || !level.noBlockCollision(entity, box.move(0, 1.05, 0))) {
                return false;
            }
        }
        if (!holds(level, BlockPos.containing(entity.position().add(way.normalize())))) {
            return false;
        }
        entity.move(MoverType.SELF, step);
        return true;
    }

    /** Whether there is ground not far below, and no lava. */
    private static boolean holds(Level level, BlockPos at) {
        BlockPos.MutableBlockPos below = at.mutable().move(0, 1, 0);
        for (int i = 0; i <= DROP + 1; i++) {
            if (level.getFluidState(below).is(FluidTags.LAVA)) {
                return false;
            }
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                return true;
            }
            below.move(0, -1, 0);
        }
        return false;
    }
}
