package io.github.virtuouz.slop.bosses.beast;

import io.github.virtuouz.slop.bosses.attack.Track;
import io.github.virtuouz.slop.bosses.entity.Boss;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Where she can stand, and how far she gets. */
public final class Ground {
    // Water may reach this high up her legs.
    private static final double WADES = 1.1;
    // Looked for around a place, in blocks.
    private static final double RING = 1;
    private static final int AROUND = 12;
    // How much higher or lower than the place she may stand.
    private static final int UP = 3;
    private static final int DOWN = 4;
    // From one step of a dash to the next, and what it may climb and fall in it.
    private static final double STEP = 0.5;
    private static final double CLIMB = 1.05;
    private static final double FALL = 1.6;

    // So much higher or lower a pool goes in one step.
    private static final int HIGHER = 3;
    private static final int LOWER = 6;

    private Ground() {}

    /**
     * The ground there, near this height: the first one with room over it, from there on up and
     * down. NaN if there is none.
     */
    static double floor(Level level, double x, double z, double near, int up, int down) {
        BlockPos start = BlockPos.containing(x, near + 0.01, z);
        if (!level.isLoaded(start)) {
            return Double.NaN;
        }
        for (int i = 0; i <= Math.max(up, down); i++) {
            for (int side : i == 0 ? new int[] {0} : new int[] {-1, 1}) {
                if (i > (side < 0 ? down : up)) {
                    continue;
                }
                BlockPos above = start.above(i * side);
                double here = top(level, above);
                double below = top(level, above.below());
                if (Double.isNaN(here) && !Double.isNaN(below)) {
                    return below;
                }
                // A slab or snow.
                if (here <= above.getY() + 0.5) {
                    return here;
                }
            }
        }
        return Double.NaN;
    }

    private static double top(Level level, BlockPos pos) {
        VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
        return shape.isEmpty() ? Double.NaN : pos.getY() + shape.max(Direction.Axis.Y);
    }

    /** Whether she can stand there: ground under most of her, room for all of her, and no lava. */
    static boolean fits(Boss boss, Vec3 feet) {
        return fits(boss, feet, 0.01);
    }

    /**
     * @param over how high over her feet the room has to begin
     */
    private static boolean fits(Boss boss, Vec3 feet, double over) {
        Level level = boss.level();
        AABB room = boss.getType().getDimensions().scale(boss.getScale()).makeBoundingBox(feet);
        if (!level.isLoaded(BlockPos.containing(feet))
                || !level.noBlockCollision(null, room.setMinY(feet.y + over).deflate(1.0E-3))) {
            return false;
        }
        BlockPos high = BlockPos.containing(feet.x, feet.y + WADES, feet.z);
        if (!level.getFluidState(high).isEmpty() || lava(level, feet)) {
            return false;
        }
        double half = room.getXsize() / 2 * 0.8;
        int firm = 0;
        for (int i = 0; i < 4; i++) {
            double x = feet.x + (i % 2 == 0 ? half : -half);
            double z = feet.z + (i < 2 ? half : -half);
            double floor = floor(level, x, z, feet.y, 1, 1);
            if (lava(level, new Vec3(x, feet.y, z))) {
                return false;
            }
            firm += Double.isNaN(floor) ? 0 : 1;
        }
        return firm >= 3;
    }

    private static boolean lava(Level level, Vec3 feet) {
        BlockPos at = BlockPos.containing(feet.x, feet.y + 0.01, feet.z);
        return level.getFluidState(at).is(FluidTags.LAVA)
                || level.getFluidState(at.below()).is(FluidTags.LAVA);
    }

    /**
     * The nearest place to this one where she can stand, or null.
     *
     * @param within blocks to the side
     * @param prey someone she has to see from there, or null
     */
    @Nullable
    static Vec3 near(Boss boss, Vec3 wanted, double within, @Nullable Entity prey) {
        for (double out = 0; out <= within; out += RING) {
            int tries = out == 0 ? 1 : AROUND;
            for (int i = 0; i < tries; i++) {
                double angle = Math.PI * 2 * i / tries;
                Vec3 feet =
                        stand(
                                boss,
                                wanted.add(out * Math.cos(angle), 0, out * Math.sin(angle)),
                                prey);
                if (feet != null) {
                    return feet;
                }
            }
        }
        return null;
    }

    /** Her place on the ground there, or null if she can't stand there or doesn't see them. */
    @Nullable
    static Vec3 stand(Boss boss, Vec3 at, @Nullable Entity prey) {
        double y = floor(boss.level(), at.x, at.z, at.y, UP, DOWN);
        if (Double.isNaN(y)) {
            return null;
        }
        Vec3 feet = new Vec3(at.x, y, at.z);
        return fits(boss, feet) && (prey == null || clear(boss, feet, prey)) ? feet : null;
    }

    /** Nothing solid is between her, standing there, and a body. */
    static boolean clear(Boss boss, Vec3 feet, Entity body) {
        Vec3 chest = feet.add(0, boss.getBbHeight() * 0.5, 0);
        return open(boss.level(), chest, body.getEyePosition())
                || open(boss.level(), chest, body.position().add(0, 0.3, 0));
    }

    static boolean open(Level level, Vec3 from, Vec3 to) {
        return level.clip(
                                new ClipContext(
                                        from,
                                        to,
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        CollisionContext.empty()))
                        .getType()
                == HitResult.Type.MISS;
    }

    /**
     * How far she gets straight ahead, in blocks: not through a wall or under a low roof, not over
     * a drop, and not into lava or deep water.
     */
    static double way(Boss boss, Vec3 from, Vec3 direction, double most) {
        double y = from.y;
        double gets = 0;
        // Where she ends, there has to be room for her legs too.
        for (double s = STEP; s <= most + 1.0E-6; s += STEP) {
            double x = from.x + direction.x * s;
            double z = from.z + direction.z * s;
            double floor = floor(boss.level(), x, z, y, 1, 2);
            if (Double.isNaN(floor)
                    || floor - y > CLIMB
                    || y - floor > FALL
                    // The next step up a slope may already be beside her legs.
                    || !fits(boss, new Vec3(x, floor, z), CLIMB)) {
                break;
            }
            y = floor;
            if (fits(boss, new Vec3(x, floor, z))) {
                gets = s;
            }
        }
        return gets;
    }

    /** Whether her next step that way is onto ground. */
    static boolean safeStep(Boss boss, Vec3 step) {
        if (step.horizontalDistanceSqr() < 1.0E-6) {
            return true;
        }
        Vec3 ahead = boss.position().add(step.multiply(1, 0, 1).normalize().scale(1.2)).add(step);
        double floor = floor(boss.level(), ahead.x, ahead.z, boss.getY(), 1, 3);
        return !Double.isNaN(floor) && !lava(boss.level(), new Vec3(ahead.x, floor, ahead.z));
    }

    /**
     * Where a pool lies there: on the nearest floor up or down, or on water and lava. Over a hole
     * it goes straight on. A roof is no floor to whoever is under it.
     */
    public static Vec3 surface(Level level, double x, double z, double near) {
        BlockPos start = BlockPos.containing(x, near + 0.01, z);
        if (!level.hasChunk(start.getX() >> 4, start.getZ() >> 4)) {
            return new Vec3(x, near, z);
        }
        for (int i = 0; i <= LOWER; i++) {
            for (int side = -1; side <= (i == 0 || i > HIGHER ? -1 : 1); side += 2) {
                BlockPos above = start.above(i * side);
                double here = cover(level, above);
                double below = cover(level, above.below());
                if (Double.isNaN(here) && !Double.isNaN(below)) {
                    return new Vec3(x, below, z);
                }
                if (here <= above.getY() + 0.5) {
                    return new Vec3(x, here, z);
                }
            }
        }
        return new Vec3(x, near, z);
    }

    /** The top of what is in a block, a fluid too. */
    private static double cover(Level level, BlockPos pos) {
        FluidState fluid = level.getFluidState(pos);
        return fluid.isEmpty() ? top(level, pos) : pos.getY() + fluid.getHeight(level, pos);
    }

    /** What she flies over in a dash. */
    public static Track lane(Level level, Vec3 from, Vec3 direction, double length) {
        return new Track(level, from, direction, length, 2, 3);
    }
}
