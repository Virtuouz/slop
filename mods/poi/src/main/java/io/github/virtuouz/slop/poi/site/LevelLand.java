package io.github.virtuouz.slop.poi.site;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Whether land is level and dry enough to put something on it without rooms or a plan, asked of the
 * chunk generator. What is left of the unevenness is for the game's own shaping of the ground.
 */
public final class LevelLand {
    /** Columns from one corner to the opposite one, both in it. */
    public record Area(int minX, int minZ, int maxX, int maxZ) {}

    private static final int STEP = 4;
    private static final int MOST_COLUMNS = 600;

    private final Terrain terrain;

    public LevelLand(ChunkGenerator generator, LevelHeightAccessor heights, RandomState random) {
        this.terrain = new Terrain(generator, heights, random, MOST_COLUMNS);
    }

    /**
     * The height to stand on, if the area and {@code margin} blocks around it fit. None too if so
     * many spots were asked for that it would take too long.
     *
     * @param maxSlope how far any ground may be above or below that height
     */
    public OptionalInt floor(Area area, int margin, int maxSlope, int maxWater) {
        try {
            List<int[]> under = columns(area, 0);
            int[] heights = new int[under.size()];
            for (int i = 0; i < heights.length; i++) {
                heights[i] = terrain.column(under.get(i)[0], under.get(i)[1]).ground();
                if (heights[i] <= terrain.minY()
                        || Math.abs(heights[i] - heights[0]) > 2 * maxSlope) {
                    return OptionalInt.empty();
                }
            }
            Arrays.sort(heights);
            int floor = heights[heights.length / 2];
            for (int out = 0; out <= margin; out += Math.max(1, margin)) {
                if (around(terrain, area, out, floor, maxSlope, maxWater).isPresent()) {
                    return OptionalInt.empty();
                }
            }
            return OptionalInt.of(floor);
        } catch (Terrain.OutOfColumns e) {
            return OptionalInt.empty();
        }
    }

    /** Why the ring {@code margin} blocks around the area doesn't suit the floor, if so. */
    static Optional<String> around(
            Terrain terrain, Area area, int margin, int floor, int maxSlope, int maxWater) {
        for (int[] at : columns(area, margin)) {
            Terrain.Column column = terrain.column(at[0], at[1]);
            int ground = column.ground();
            if (ground <= terrain.minY()) {
                return Optional.of("beside the void");
            }
            if (column.top() > ground) {
                if (column.at(ground) == Terrain.Cell.LAVA) {
                    return Optional.of("beside lava");
                }
                if (column.top() - ground > maxWater) {
                    return Optional.of("beside water");
                }
            }
            if (Math.abs(ground - floor) > maxSlope) {
                return Optional.of(ground > floor ? "in a hillside" : "over a slope");
            }
        }
        return Optional.empty();
    }

    /** The whole area about every 4 blocks, or only the ring around it if there is a margin. */
    private static List<int[]> columns(Area area, int margin) {
        List<int[]> columns = new ArrayList<>();
        int[] xs = line(area.minX() - margin, area.maxX() + margin);
        int[] zs = line(area.minZ() - margin, area.maxZ() + margin);
        for (int i = 0; i < xs.length; i++) {
            for (int j = 0; j < zs.length; j++) {
                boolean edge = i == 0 || j == 0 || i == xs.length - 1 || j == zs.length - 1;
                if (edge || margin == 0) {
                    columns.add(new int[] {xs[i], zs[j]});
                }
            }
        }
        return columns;
    }

    private static int[] line(int from, int to) {
        int steps = Math.max(1, (to - from + STEP - 1) / STEP);
        int[] line = new int[steps + 1];
        for (int i = 0; i <= steps; i++) {
            line[i] = from + Math.round((float) i * (to - from) / steps);
        }
        return line;
    }
}
