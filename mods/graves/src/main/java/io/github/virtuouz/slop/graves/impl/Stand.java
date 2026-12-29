package io.github.virtuouz.slop.graves.impl;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

/**
 * Where Sorrow stops: on flat ground with room for all of it, also behind it, where it steps out of
 * the air. Never loads anything.
 */
record Stand(Vec3 pos, float yaw) {
    private static final int IN_SIGHT = 12;
    private static final int OUTSIDE = 24;
    private static final int UP = 4;
    // So that it stops before the player and not on them.
    private static final double BEST = 5;
    private static final double LEAST = 3;

    // Along the way it looks: from its hooves back to where it comes from, and its head and lamp.
    private static final int BACK = 3;
    private static final int FRONT = 1;
    private static final double HALF = 0.95;
    // With the lamp above its head, or at least without.
    private static final double[] HIGH = {3.9, 2.9};
    private static final double LITTLE = 0.01;

    /** Around the middle, the best distance first. */
    private static final List<int[]> COLUMNS =
            IntStream.rangeClosed(-OUTSIDE, OUTSIDE)
                    .boxed()
                    .flatMap(x ->
                            IntStream.rangeClosed(-OUTSIDE, OUTSIDE)
                                    .mapToObj(z -> new int[] {x, z}))
                    .filter(at -> Math.hypot(at[0], at[1]) >= LEAST)
                    .sorted(
                            Comparator.comparingDouble(
                                    at -> Math.abs(Math.hypot(at[0], at[1]) - BEST)))
                    .toList();

    /**
     * Within sight of this place, or else under the open sky near it.
     *
     * @return null if there is no room
     */
    @Nullable
    static Stand find(ServerLevel level, BlockPos around) {
        for (double high : HIGH) {
            Stand stand = find(level, around, high);
            if (stand != null) {
                return stand;
            }
        }
        return null;
    }

    @Nullable
    private static Stand find(ServerLevel level, BlockPos around, double high) {
        Vec3 eyes = Vec3.atBottomCenterOf(around).add(0, 1.6, 0);
        for (int[] at : COLUMNS) {
            if (Math.max(Math.abs(at[0]), Math.abs(at[1])) > IN_SIGHT) {
                continue;
            }
            for (int up = UP; up >= -UP; up--) {
                BlockPos feet = around.offset(at[0], up, at[1]);
                Stand stand = at(level, feet, around, high);
                if (stand != null && sees(level, eyes, stand.pos.add(0, 1.6, 0))) {
                    return stand;
                }
            }
        }
        for (int[] at : COLUMNS) {
            BlockPos column = around.offset(at[0], 0, at[1]);
            if (!level.isLoaded(column) || level.dimensionType().hasCeiling()) {
                continue;
            }
            BlockPos feet = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
            Stand stand =
                    Math.abs(feet.getY() - around.getY()) > OUTSIDE
                            ? null
                            : at(level, feet, around, high);
            if (stand != null) {
                return stand;
            }
        }
        return null;
    }

    private static boolean sees(ServerLevel level, Vec3 from, Vec3 to) {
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

    /** Looking at the middle as well as it can. */
    @Nullable
    static Stand at(ServerLevel level, BlockPos feet, BlockPos middle, double high) {
        if (!level.isLoaded(feet) || !isGround(level, feet.below())) {
            return null;
        }
        Vec3 pos = Vec3.atBottomCenterOf(feet);
        Vec3 toMiddle = Vec3.atBottomCenterOf(middle).subtract(pos);
        return Direction.Plane.HORIZONTAL.stream()
                .sorted(
                        Comparator.comparingDouble(
                                to -> -to.getStepX() * toMiddle.x - to.getStepZ() * toMiddle.z))
                .filter(to -> hasRoom(level, feet, to, high))
                .findFirst()
                .map(to -> new Stand(pos, to.toYRot()))
                .orElse(null);
    }

    private static boolean hasRoom(ServerLevel level, BlockPos feet, Direction to, double high) {
        Direction side = to.getClockWise();
        for (int along = -BACK; along <= FRONT; along++) {
            for (int across = -1; across <= 1; across++) {
                BlockPos cell = feet.relative(to, along).relative(side, across);
                // The ground carries its hooves. Where only its sides are, a hole is no harm.
                if (!level.isLoaded(cell)
                        || across == 0 && !isGround(level, cell.below())
                        || level.getBlockState(cell).is(BlockTags.FIRE)) {
                    return false;
                }
            }
        }
        Vec3 pos = Vec3.atBottomCenterOf(feet);
        Vec3 way = Vec3.atLowerCornerOf(to.getNormal());
        Vec3 aside = Vec3.atLowerCornerOf(side.getNormal()).scale(HALF);
        AABB room =
                new AABB(
                        pos.add(way.scale(-BACK - 0.5)).subtract(aside).add(0, LITTLE, 0),
                        pos.add(way.scale(FRONT + 0.5)).add(aside).add(0, high, 0));
        return level.getWorldBorder().isWithinBounds(room)
                && !level.containsAnyLiquid(room)
                && level.noCollision(null, room);
    }

    private static boolean isGround(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isFaceSturdy(level, pos, Direction.UP);
    }
}
