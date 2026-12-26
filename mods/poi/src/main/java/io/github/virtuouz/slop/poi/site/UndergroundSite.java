package io.github.virtuouz.slop.poi.site;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.planner.data.Fields;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import java.util.List;
import java.util.Random;

/**
 * In the rock. No fluid touches the place, and only a little of it may be cave. Caves that are
 * carved later aren't known, so what is built here has to close its own walls. The ground of the
 * site is the land above, for a way up.
 */
final class UndergroundSite implements SiteKind<UndergroundSite.Settings> {
    /**
     * @param minDepth fewest blocks between the place and the lowest land above it
     * @param maxDepth most of them
     * @param maxOpen share of the space that may already be cave
     * @param shaft whether a way leads up, so that the land above has to be dry
     */
    record Settings(int minDepth, int maxDepth, float maxOpen, boolean shaft) {}

    /** Rock wanted around the place. */
    private static final int MARGIN = 3;

    /** Kept free at the bottom of the world, where bedrock lies. */
    private static final int BOTTOM = 8;

    private static final int DEPTHS = 3;

    private static final String WET = "the way up ends in water";

    private static final Codec<Settings> SETTINGS =
            Fields.<Settings>strict(
                            RecordCodecBuilder.mapCodec(instance ->
                                    instance.group(
                                                    Codec.intRange(1, 1024)
                                                            .optionalFieldOf("min_depth", 8)
                                                            .forGetter(Settings::minDepth),
                                                    Codec.intRange(1, 1024)
                                                            .optionalFieldOf("max_depth", 32)
                                                            .forGetter(Settings::maxDepth),
                                                    Codec.floatRange(0, 1)
                                                            .optionalFieldOf("max_open", 0.1F)
                                                            .forGetter(Settings::maxOpen),
                                                    Codec.BOOL
                                                            .optionalFieldOf("shaft", false)
                                                            .forGetter(Settings::shaft))
                                            .apply(instance, Settings::new)))
                    .validate(settings ->
                            settings.minDepth <= settings.maxDepth
                                    ? DataResult.success(settings)
                                    : DataResult.error(() -> "min_depth is larger than max_depth"));

    @Override
    public Codec<Settings> settings() {
        return SETTINGS;
    }

    @Override
    public Verdict judge(Footprint area, Terrain terrain, Settings settings, Random random) {
        Grid grid = new Grid(area);
        // Asks for 4 columns; the rest can need almost 100.
        if (settings.shaft() && everyWayUpIsWet(grid, terrain)) {
            return SiteKind.refused(WET);
        }
        List<Grid.Point> points = grid.points();
        int surface = Integer.MAX_VALUE;
        for (Grid.Point point : points) {
            int ground = terrain.column(point.x(), point.z()).ground();
            if (ground <= terrain.minY()) {
                return SiteKind.refused("over the void");
            }
            surface = Math.min(surface, ground);
        }
        String reason = "too little rock";
        for (int i = 0; i < DEPTHS; i++) {
            int depth =
                    settings.minDepth()
                            + random.nextInt(settings.maxDepth() - settings.minDepth() + 1);
            // The last try is the least a place needs.
            int height =
                    i == DEPTHS - 1
                            ? area.minHeight()
                            : area.minHeight()
                                    + random.nextInt(area.maxHeight() - area.minHeight() + 1);
            int floor = surface - depth - height;
            if (floor - MARGIN < terrain.minY() + BOTTOM) {
                continue;
            }
            reason = fill(grid, terrain, settings, floor, height);
            if (reason == null) {
                Facing entrance = Facing.values()[random.nextInt(4)];
                if (settings.shaft()) {
                    entrance = grid.entrance(terrain, MARGIN, floor, random);
                    Grid.Point up = grid.outside(entrance, MARGIN).get(0);
                    Terrain.Column column = terrain.column(up.x(), up.z());
                    if (column.top() > column.ground()) {
                        return SiteKind.refused(WET);
                    }
                }
                return new Spot(
                        floor,
                        height,
                        entrance,
                        grid.ground((x, z) -> terrain.column(x, z).ground(), floor));
            }
        }
        return SiteKind.refused(reason);
    }

    /**
     * Whether the way up has to end in water, wherever the floor will be. All four sides must be
     * higher than the place, so the entrance is on the lowest, as that is closest to the floor.
     */
    private static boolean everyWayUpIsWet(Grid grid, Terrain terrain) {
        int lowest = Integer.MAX_VALUE;
        boolean wet = true;
        for (Facing side : Facing.values()) {
            Grid.Point up = grid.outside(side, MARGIN).get(0);
            Terrain.Column column = terrain.column(up.x(), up.z());
            boolean water = column.top() > column.ground();
            if (column.ground() < lowest) {
                lowest = column.ground();
                wet = water;
            } else if (column.ground() == lowest) {
                wet &= water;
            }
        }
        return wet;
    }

    /** Why the rock at this height won't do, or null. */
    private static String fill(
            Grid grid, Terrain terrain, Settings settings, int floor, int height) {
        int open = 0;
        int cells = 0;
        for (Grid.Point point : grid.points()) {
            Terrain.Column column = terrain.column(point.x(), point.z());
            for (int y = floor - MARGIN; y < floor + height + MARGIN; y++) {
                Terrain.Cell cell = column.at(y);
                if (cell == Terrain.Cell.WATER || cell == Terrain.Cell.LAVA) {
                    return "a fluid in the way";
                }
                open += cell == Terrain.Cell.AIR ? 1 : 0;
                cells++;
            }
        }
        if (open > settings.maxOpen() * cells) {
            return "too much cave";
        }
        for (Facing side : Facing.values()) {
            Grid.Point point = grid.outside(side, MARGIN).get(0);
            Terrain.Column column = terrain.column(point.x(), point.z());
            for (int y = floor - MARGIN; y < floor + height + MARGIN; y++) {
                Terrain.Cell cell = column.at(y);
                if (cell == Terrain.Cell.WATER || cell == Terrain.Cell.LAVA) {
                    return "a fluid next to it";
                }
            }
            if (column.ground() < floor + height) {
                return "open to the side";
            }
        }
        return null;
    }
}
