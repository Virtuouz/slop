package io.github.virtuouz.slop.poi.site;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.planner.data.Fields;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * On solid ground under a ceiling, as in the Nether. Columns are searched from below, because their
 * top is the ceiling's. The floor is above the sea, and no fluid lies in or under the ground there.
 */
final class BelowCeilingSite implements SiteKind<BelowCeilingSite.Settings> {
    /**
     * @param maxSlope most blocks between the highest and lowest ground under the place
     * @param roofMargin fewest blocks between the place and the highest block of the ceiling
     */
    record Settings(int maxSlope, int roofMargin) {}

    /** How far out fluids are looked for. */
    private static final int MARGIN = 4;

    /** Solid blocks wanted under the ground. */
    private static final int THICKNESS = 4;

    /** Floors of the middle column that are tried. */
    private static final int FLOORS = 6;

    private static final Codec<Settings> SETTINGS =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Codec.intRange(0, 64)
                                                    .optionalFieldOf("max_slope", 4)
                                                    .forGetter(Settings::maxSlope),
                                            Codec.intRange(0, 64)
                                                    .optionalFieldOf("roof_margin", 8)
                                                    .forGetter(Settings::roofMargin))
                                    .apply(instance, Settings::new)));

    @Override
    public Codec<Settings> settings() {
        return SETTINGS;
    }

    /**
     * Lava, steps and pillars leave little level ground, so most tries fail. They cost little: a
     * column of the Nether takes a fortieth of the time of one in the Overworld.
     */
    @Override
    public int tries() {
        return 16;
    }

    @Override
    public Verdict judge(Footprint area, Terrain terrain, Settings settings, Random random) {
        Grid grid = new Grid(area);
        Grid.Point middle = grid.points().get(4);
        Terrain.Column column = terrain.column(middle.x(), middle.z());
        List<Integer> floors = new ArrayList<>();
        int lowest = Math.max(terrain.seaLevel() + 1, terrain.minY() + THICKNESS);
        for (int y = lowest; y < column.top() - area.minHeight(); y++) {
            if (column.at(y) == Terrain.Cell.AIR && solidUnder(column, y)) {
                floors.add(y);
            }
        }
        String reason = "no ground under a ceiling";
        for (int i = 0; i < FLOORS && !floors.isEmpty(); i++) {
            int near = floors.remove(random.nextInt(floors.size()));
            Verdict verdict = at(grid, area, terrain, settings, near, random);
            if (verdict instanceof Refused refused) {
                reason = refused.reason();
            } else {
                return verdict;
            }
        }
        return SiteKind.refused(reason);
    }

    private Verdict at(
            Grid grid,
            Footprint area,
            Terrain terrain,
            Settings settings,
            int near,
            Random random) {
        List<Grid.Point> points = grid.points();
        int[] heights = new int[points.size()];
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int i = 0; i < heights.length; i++) {
            Terrain.Column column = terrain.column(points.get(i).x(), points.get(i).z());
            int ground = ground(column, near, settings.maxSlope());
            if (ground == Integer.MIN_VALUE) {
                return SiteKind.refused("no solid ground all over");
            }
            heights[i] = ground;
            lowest = Math.min(lowest, ground);
            highest = Math.max(highest, ground);
            if (highest - lowest > settings.maxSlope()) {
                return SiteKind.refused("too steep");
            }
        }
        int[] sorted = heights.clone();
        Arrays.sort(sorted);
        int floor = sorted[sorted.length / 2];
        int height = area.maxHeight();
        for (int i = 0; i < heights.length; i++) {
            Terrain.Column column = terrain.column(points.get(i).x(), points.get(i).z());
            // The highest block of the column belongs to the ceiling.
            int limit = column.ground() - settings.roofMargin();
            int y = Math.max(floor, heights[i]);
            while (y < limit && y - floor < height && column.at(y) == Terrain.Cell.AIR) {
                y++;
            }
            height = Math.min(height, y - floor);
            if (height < area.minHeight()) {
                return SiteKind.refused("too little room under the ceiling");
            }
        }
        for (Facing side : Facing.values()) {
            for (Grid.Point point : grid.outside(side, MARGIN)) {
                Terrain.Column column = terrain.column(point.x(), point.z());
                for (int y = floor - THICKNESS; y < floor + 2; y++) {
                    Terrain.Cell cell = column.at(y);
                    if (cell == Terrain.Cell.LAVA || cell == Terrain.Cell.WATER) {
                        return SiteKind.refused("a fluid next to it");
                    }
                }
            }
        }
        // Outside the place a column's highest block is the ceiling, so the floor's own are asked.
        int[] outside = new int[4];
        Facing best = null;
        int bestCost = Integer.MAX_VALUE;
        int first = random.nextInt(4);
        for (int i = 0; i < outside.length; i++) {
            Facing side = Facing.values()[(first + i) % 4];
            Grid.Point point = grid.outside(side, MARGIN).get(0);
            int ground = ground(terrain.column(point.x(), point.z()), floor, MARGIN * 2);
            int cost = ground == Integer.MIN_VALUE ? 1000 : Math.abs(ground - floor);
            if (cost < bestCost) {
                best = side;
                bestCost = cost;
            }
        }
        return new Spot(
                floor,
                height,
                best,
                grid.ground(
                        (x, z) -> ground(terrain.column(x, z), near, settings.maxSlope()), floor));
    }

    /**
     * The first free y above solid ground that is closest to {@code near}, at most {@code reach}
     * away, or {@link Integer#MIN_VALUE}.
     */
    private static int ground(Terrain.Column column, int near, int reach) {
        for (int step = 0; step <= reach; step++) {
            for (int y : new int[] {near - step, near + step}) {
                if (column.at(y) == Terrain.Cell.AIR && solidUnder(column, y)) {
                    return y;
                }
            }
        }
        return Integer.MIN_VALUE;
    }

    private static boolean solidUnder(Terrain.Column column, int y) {
        for (int below = 1; below <= THICKNESS; below++) {
            if (column.at(y - below) != Terrain.Cell.SOLID) {
                return false;
            }
        }
        return true;
    }
}
