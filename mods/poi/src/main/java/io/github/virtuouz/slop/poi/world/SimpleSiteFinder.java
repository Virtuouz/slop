package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;

/** A flat rectangle around the middle of the chunk, at a height that roughly fits. */
final class SimpleSiteFinder implements SiteFinder {
    /** Wider sites would reach further from their chunk than the game follows a structure. */
    static final int MAX_SIDE = 96;

    private static final int MAX_HEIGHT = 64;

    /** The largest step in the ground under a site on the surface. */
    private static final int MAX_SLOPE = 8;

    @Override
    public Optional<Found> find(Structure.GenerationContext context, Poi poi) {
        RandomSource random = context.random();
        int width = size(poi.size().width(), MAX_SIDE, random);
        int length = size(poi.size().length(), MAX_SIDE, random);
        int height = size(poi.size().height(), MAX_HEIGHT, random);
        Facing entrance = Facing.values()[random.nextInt(Facing.values().length)];
        ChunkPos chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX() - width / 2;
        int z = chunk.getMiddleBlockZ() - length / 2;
        OptionalInt y =
                switch (poi.site()) {
                    case "slop_poi:underground" -> underground(context, height);
                    case "slop_poi:nether" -> cavern(context);
                    default -> surface(context, x, z, width, length);
                };
        if (y.isEmpty()
                || y.getAsInt() <= context.heightAccessor().getMinBuildHeight()
                || y.getAsInt() + height >= context.heightAccessor().getMaxBuildHeight()) {
            return Optional.empty();
        }
        return Optional.of(
                new Found(
                        new Site(poi.site(), width, length, height, entrance, List.of()),
                        new BlockPos(x, y.getAsInt(), z)));
    }

    private static int size(IntRange range, int most, RandomSource random) {
        int min = Math.min(range.min(), most);
        int max = Math.min(range.max(), most);
        return min + random.nextInt(max - min + 1);
    }

    /** The ground's height, if it is dry and fairly flat at the corners and the middle. */
    private static OptionalInt surface(
            Structure.GenerationContext context, int x, int z, int width, int length) {
        int[][] points = {
            {width / 2, length / 2},
            {0, 0},
            {width - 1, 0},
            {0, length - 1},
            {width - 1, length - 1}
        };
        int middle = 0;
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int i = 0; i < points.length; i++) {
            int top =
                    top(
                            context,
                            x + points[i][0],
                            z + points[i][1],
                            Heightmap.Types.WORLD_SURFACE_WG);
            if (top
                    != top(
                            context,
                            x + points[i][0],
                            z + points[i][1],
                            Heightmap.Types.OCEAN_FLOOR_WG)) {
                return OptionalInt.empty();
            }
            middle = i == 0 ? top : middle;
            lowest = Math.min(lowest, top);
            highest = Math.max(highest, top);
        }
        return highest - lowest > MAX_SLOPE ? OptionalInt.empty() : OptionalInt.of(middle);
    }

    private static int top(
            Structure.GenerationContext context, int x, int z, Heightmap.Types type) {
        return context.chunkGenerator()
                .getFirstOccupiedHeight(
                        x, z, type, context.heightAccessor(), context.randomState());
    }

    private static OptionalInt underground(Structure.GenerationContext context, int height) {
        ChunkPos chunk = context.chunkPos();
        int ground =
                top(
                        context,
                        chunk.getMiddleBlockX(),
                        chunk.getMiddleBlockZ(),
                        Heightmap.Types.OCEAN_FLOOR_WG);
        int lowest = context.heightAccessor().getMinBuildHeight() + 8;
        int highest = ground - height - 8;
        return highest < lowest
                ? OptionalInt.empty()
                : OptionalInt.of(lowest + context.random().nextInt(highest - lowest + 1));
    }

    /** The lowest floor above the lava with room to stand, under the middle of the chunk. */
    private static OptionalInt cavern(Structure.GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        NoiseColumn column =
                context.chunkGenerator()
                        .getBaseColumn(
                                chunk.getMiddleBlockX(),
                                chunk.getMiddleBlockZ(),
                                context.heightAccessor(),
                                context.randomState());
        for (int y = context.chunkGenerator().getSeaLevel(); y < 100; y++) {
            if (!column.getBlock(y).isAir()
                    && column.getBlock(y).getFluidState().isEmpty()
                    && column.getBlock(y + 1).isAir()
                    && column.getBlock(y + 2).isAir()) {
                return OptionalInt.of(y);
            }
        }
        return OptionalInt.empty();
    }
}
