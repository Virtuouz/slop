package io.github.virtuouz.slop.graves.client;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Where soot lies around a grave: on the ground that is there, step by step, never on air. */
final class SootGround {
    /** Of its picture, in blocks. */
    static final double SIZE = 36 / 16.0;

    // Half a block, for stairs and slabs.
    private static final double STEP = 0.5;
    private static final double UP = 0.6;
    private static final double DOWN = 1.1;
    private static final double ABOVE = 0.02;

    /** A flat piece of ground from a corner on. */
    record Patch(double x, double y, double z, double wide, double deep) {}

    private SootGround() {}

    static List<Patch> under(BlockGetter level, Vec3 grave) {
        List<Patch> all = new ArrayList<>();
        double x = grave.x - SIZE / 2;
        double z = grave.z - SIZE / 2;
        boolean whole = true;
        for (double fromX = x; fromX < x + SIZE; fromX = next(fromX)) {
            for (double fromZ = z; fromZ < z + SIZE; fromZ = next(fromZ)) {
                double wide = Math.min(next(fromX), x + SIZE) - fromX;
                double deep = Math.min(next(fromZ), z + SIZE) - fromZ;
                OptionalDouble height =
                        height(level, fromX + wide / 2, grave.y, fromZ + deep / 2);
                if (height.isEmpty()) {
                    whole = false;
                    continue;
                }
                double y = height.getAsDouble() + ABOVE;
                whole &= all.isEmpty() || all.getFirst().y == y;
                all.add(new Patch(fromX, y, fromZ, wide, deep));
            }
        }
        return whole && !all.isEmpty()
                ? List.of(new Patch(x, all.getFirst().y, z, SIZE, SIZE))
                : List.copyOf(all);
    }

    private static double next(double from) {
        return (Math.floor(from / STEP) + 1) * STEP;
    }

    private static OptionalDouble height(BlockGetter level, double x, double y, double z) {
        for (int i = Mth.floor(y + UP); i >= Mth.floor(y - DOWN) - 1; i--) {
            BlockPos pos = BlockPos.containing(x, i, z);
            BlockState state = level.getBlockState(pos);
            // One layer of snow is nothing to stand on, but would cover the soot.
            VoxelShape shape =
                    state.is(Blocks.SNOW)
                            ? state.getShape(level, pos)
                            : state.getCollisionShape(level, pos);
            double top = Double.NEGATIVE_INFINITY;
            for (AABB box : shape.toAabbs()) {
                if (box.minX <= x - pos.getX()
                        && box.maxX >= x - pos.getX()
                        && box.minZ <= z - pos.getZ()
                        && box.maxZ >= z - pos.getZ()) {
                    top = Math.max(top, i + box.maxY);
                }
            }
            if (top > y + UP) {
                return OptionalDouble.empty();
            }
            if (top != Double.NEGATIVE_INFINITY) {
                return top < y - DOWN ? OptionalDouble.empty() : OptionalDouble.of(top);
            }
        }
        return OptionalDouble.empty();
    }
}
