package io.github.virtuouz.slop.graves.impl;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Where a grave stands. Never loads anything. */
final class Places {
    /** Graves this close together couldn't be told apart. */
    static final double APART = 1;

    private static final int RINGS = 4;
    private static final int OUT = 5;
    private static final int NEAR = 16;
    private static final double LITTLE = 0.01;

    /** Offsets around a column, the nearest first. */
    private static final List<int[]> COLUMNS =
            IntStream.rangeClosed(-NEAR, NEAR)
                    .boxed()
                    .flatMap(
                            x -> IntStream.rangeClosed(-NEAR, NEAR).mapToObj(z -> new int[] {x, z}))
                    .sorted(Comparator.comparingInt(at -> at[0] * at[0] + at[1] * at[1]))
                    .toList();

    private Places() {}

    /**
     * For a death here.
     *
     * @param last where the player last stood in this dimension
     * @param others the graves that stand already
     */
    static Vec3 find(ServerLevel level, Vec3 death, @Nullable Vec3 last, List<Vec3> others) {
        Vec3 inside = level.getWorldBorder().clampToBounds(death).getCenter();
        Vec3 from = new Vec3(inside.x, death.y, inside.z);
        Vec3 base = from.y < level.getMinBuildHeight() ? null : settle(level, from);
        if (base == null) {
            Vec3 stood =
                    last != null
                            ? last
                            : new Vec3(
                                    from.x,
                                    Math.max(from.y, level.getMinBuildHeight() + 1),
                                    from.z);
            Vec3 ground = settle(level, stood);
            base = ground != null ? ground : beside(level, stood, stood);
        }
        return apart(level, base, others);
    }

    /** Where a grave has to go now, as the world around it has changed. The same if it can stay. */
    static Vec3 still(ServerLevel level, Vec3 pos) {
        if (!isLoaded(level, BlockPos.containing(pos))) {
            return pos;
        }
        boolean clear = isClear(level, pos);
        Vec3 ground = settle(level, pos);
        if (clear && ground != null) {
            // It may hang above a hole or a pool of lava.
            return pos;
        }
        return ground != null ? ground : beside(level, pos, pos);
    }

    /** For what falls out of a grave: beside lava or a chasm, if there is firm ground near. */
    static Vec3 firm(ServerLevel level, Vec3 pos) {
        Vec3 ground = settle(level, pos);
        return ground != null && isGround(level, ground) ? pos : beside(level, pos, pos);
    }

    /** Whether something solid is right below. */
    static boolean isGround(ServerLevel level, Vec3 pos) {
        BlockPos below = BlockPos.containing(pos.x, pos.y - LITTLE, pos.z);
        return isLoaded(level, below)
                && top(level, below) > 0
                && !level.getFluidState(below).is(FluidTags.LAVA);
    }

    /** The game's own question says no above and below the world, where graves can stand too. */
    static boolean isLoaded(ServerLevel level, BlockPos pos) {
        return level.hasChunk(
                SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ()));
    }

    private static boolean isLava(ServerLevel level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.LAVA);
    }

    /** How far up a block reaches, 0 if one can be in it. */
    private static double top(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.POWDER_SNOW)) {
            return 1;
        }
        VoxelShape shape = state.getCollisionShape(level, pos);
        return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
    }

    private static boolean isFree(ServerLevel level, BlockPos pos) {
        return top(level, pos) == 0 && !isLava(level, pos);
    }

    /** Free, or on top of a low block such as a slab. */
    private static boolean isClear(ServerLevel level, Vec3 pos) {
        BlockPos cell = BlockPos.containing(pos);
        return !isLava(level, cell) && top(level, cell) <= pos.y - cell.getY() + LITTLE;
    }

    /** The first ground below, or the surface of lava. Null if there is only the void. */
    @Nullable
    private static Vec3 settle(ServerLevel level, Vec3 from) {
        int lowest = level.getMinBuildHeight();
        int highest = level.getMaxBuildHeight() - 1;
        BlockPos cell = BlockPos.containing(from.x, Mth.clamp(from.y, lowest, highest), from.z);
        if (!isLoaded(level, cell)) {
            return null;
        }
        if (isLava(level, cell)) {
            while (isLava(level, cell) && cell.getY() <= highest) {
                cell = cell.above();
            }
        } else if (isClear(level, from) && top(level, cell) > 0) {
            return on(level, cell);
        }
        if (!isFree(level, cell)) {
            cell = out(level, cell);
        }
        for (; cell.getY() >= lowest; cell = cell.below()) {
            BlockPos below = cell.below();
            if (isLava(level, below)) {
                return Vec3.atBottomCenterOf(cell);
            }
            if (top(level, below) > 0) {
                return on(level, below);
            }
        }
        return null;
    }

    private static Vec3 on(ServerLevel level, BlockPos block) {
        return Vec3.atBottomCenterOf(block).add(0, top(level, block), 0);
    }

    /** Out of solid blocks: a short way to any side, else straight up. */
    private static BlockPos out(ServerLevel level, BlockPos in) {
        for (BlockPos near : BlockPos.withinManhattan(in, OUT, OUT, OUT)) {
            if (isLoaded(level, near)
                    && near.getY() >= level.getMinBuildHeight()
                    && isFree(level, near)) {
                return near.immutable();
            }
        }
        BlockPos up = in;
        while (up.getY() < level.getMaxBuildHeight() && !isFree(level, up)) {
            up = up.above();
        }
        return up;
    }

    /** The nearest solid ground around, or else what is given. */
    private static Vec3 beside(ServerLevel level, Vec3 pos, Vec3 otherwise) {
        for (int[] at : COLUMNS) {
            Vec3 from = pos.add(at[0], 2, at[1]);
            BlockPos cell = BlockPos.containing(from);
            if (!isLoaded(level, cell) || !isFree(level, cell)) {
                continue;
            }
            Vec3 ground = settle(level, from);
            if (ground != null && pos.y - ground.y <= NEAR && isGround(level, ground)) {
                return ground;
            }
        }
        return otherwise;
    }

    private static Vec3 apart(ServerLevel level, Vec3 base, List<Vec3> others) {
        for (int[] at : COLUMNS) {
            if (Math.max(Math.abs(at[0]), Math.abs(at[1])) > RINGS) {
                continue;
            }
            Vec3 place = base;
            if (at[0] != 0 || at[1] != 0) {
                Vec3 from = base.add(at[0], 1, at[1]);
                BlockPos cell = BlockPos.containing(from);
                place = isLoaded(level, cell) && isFree(level, cell) ? settle(level, from) : null;
                if (place == null || Math.abs(place.y - base.y) > 2) {
                    continue;
                }
            }
            Vec3 here = place;
            if (others.stream().allMatch(one -> one.distanceTo(here) >= APART - LITTLE)) {
                return here;
            }
        }
        return base;
    }
}
