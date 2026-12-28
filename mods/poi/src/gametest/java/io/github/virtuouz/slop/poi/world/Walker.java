package io.github.virtuouz.slop.poi.world;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Goes wherever a player could walk, jump one block up or drop a few down, by the blocks that
 * really stand in the world and none of the plan. It swims and climbs nowhere but on ladders, and
 * doesn't enter fluids.
 */
final class Walker {
    private static final double WIDTH = 0.6;
    private static final double HEIGHT = 1.8;
    private static final double JUMP = 1.25;
    private static final int DROP = 3;

    /** Feet at a height of {@code half} half blocks. */
    record At(int x, int half, int z) {
        BlockPos pos() {
            return new BlockPos(x, Math.floorDiv(half, 2), z);
        }
    }

    private final BlockGetter level;
    private final BoundingBox area;
    final Set<At> reached = new HashSet<>();

    Walker(BlockGetter level, BoundingBox area) {
        this.level = level;
        this.area = area;
    }

    /** Whether some part of the box was stood in. */
    boolean stoodIn(BoundingBox box) {
        return reached.stream().anyMatch(at -> box.isInside(at.pos()));
    }

    void walk(BlockPos from) {
        Deque<At> next = new ArrayDeque<>();
        for (int half = from.getY() * 2 + 2; half >= from.getY() * 2 - 6; half--) {
            At at = new At(from.getX(), half, from.getZ());
            if (stands(at)) {
                next.add(at);
                reached.add(at);
                break;
            }
        }
        while (!next.isEmpty()) {
            At at = next.remove();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                int x = at.x() + side.getStepX();
                int z = at.z() + side.getStepZ();
                if (!area.isInside(new BlockPos(x, at.pos().getY(), z))) {
                    continue;
                }
                for (int half = at.half() + 2; half >= at.half() - 2 * DROP; half--) {
                    At to = new At(x, half, z);
                    if (stands(to)) {
                        int high = Math.max(half, at.half());
                        if (free(at.x(), high, at.z()) && free(x, high, z)) {
                            if (reached.add(to)) {
                                next.add(to);
                            }
                            break;
                        }
                    }
                }
            }
            for (int half : List.of(at.half() + 2, at.half() - 2)) {
                At to = new At(at.x(), half, at.z());
                boolean ladder =
                        level.getBlockState(at.pos()).getBlock() instanceof LadderBlock
                                || level.getBlockState(to.pos()).getBlock() instanceof LadderBlock;
                if (ladder && free(at.x(), half, at.z()) && reached.add(to)) {
                    next.add(to);
                }
            }
        }
    }

    private boolean free(int x, int half, int z) {
        double y = half / 2.0;
        AABB body =
                new AABB(
                        x + 0.5 - WIDTH / 2,
                        // A carpet is stepped on without a jump.
                        y + 0.1,
                        z + 0.5 - WIDTH / 2,
                        x + 0.5 + WIDTH / 2,
                        y + HEIGHT,
                        z + 0.5 + WIDTH / 2);
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        x, (int) Math.floor(y), z, x, (int) Math.floor(y + HEIGHT), z)) {
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            for (AABB box : shape.toAabbs()) {
                if (box.move(pos).intersects(body)) {
                    return false;
                }
            }
            if (!level.getFluidState(pos).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private boolean stands(At at) {
        double y = at.half() / 2.0;
        BlockPos under = BlockPos.containing(at.x(), y - 0.01, at.z());
        VoxelShape shape = level.getBlockState(under).getCollisionShape(level, under);
        if (shape.isEmpty()) {
            return false;
        }
        double top = under.getY() + shape.max(Direction.Axis.Y);
        return Math.abs(top - y) <= JUMP / 4 && top <= y + 0.01 && free(at.x(), at.half(), at.z());
    }
}
