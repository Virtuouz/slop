package io.github.virtuouz.slop.poi.site;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.planner.data.Fields;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * On top of the land: flat enough, no cliffs and no deep water. The floor lies at the middle of the
 * ground's heights and never under water; what differs from it becomes foundation or digging.
 */
final class SurfaceSite implements SiteKind<SurfaceSite.Settings> {
    /**
     * @param maxSlope most blocks between the highest and lowest ground under the place
     * @param maxWater deepest water it may stand in
     * @param apron how far around the walls the land has to be as good as under them, so that no
     *     corner hangs over a bank and no wall is buried in a hill; 0 only looks at the middle of
     *     each side
     */
    record Settings(int maxSlope, int maxWater, int apron) {}

    /** How far out cliffs are looked for. */
    private static final int MARGIN = 4;

    private static final Codec<Settings> SETTINGS =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Codec.intRange(0, 64)
                                                    .optionalFieldOf("max_slope", 3)
                                                    .forGetter(Settings::maxSlope),
                                            Codec.intRange(0, 16)
                                                    .optionalFieldOf("max_water", 1)
                                                    .forGetter(Settings::maxWater),
                                            Codec.intRange(0, 16)
                                                    .optionalFieldOf("apron", 0)
                                                    .forGetter(Settings::apron))
                                    .apply(instance, Settings::new)));

    @Override
    public Codec<Settings> settings() {
        return SETTINGS;
    }

    @Override
    public Verdict judge(Footprint area, Terrain terrain, Settings settings, Random random) {
        if (area.ceiling()) {
            return SiteKind.refused("the top of this dimension is its ceiling");
        }
        Grid grid = new Grid(area);
        List<Grid.Point> points = grid.points();
        int[] heights = new int[points.size()];
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        int water = Integer.MIN_VALUE;
        for (int i = 0; i < heights.length; i++) {
            Terrain.Column column = terrain.column(points.get(i).x(), points.get(i).z());
            int ground = column.ground();
            if (ground <= terrain.minY()) {
                return SiteKind.refused("over the void");
            }
            int top = column.top();
            if (top > ground) {
                if (column.at(ground) == Terrain.Cell.LAVA) {
                    return SiteKind.refused("lava");
                }
                if (top - ground > settings.maxWater()) {
                    return SiteKind.refused("deep water");
                }
                water = Math.max(water, top);
            }
            heights[i] = ground;
            lowest = Math.min(lowest, ground);
            highest = Math.max(highest, ground);
            if (highest - lowest > settings.maxSlope()) {
                return SiteKind.refused("too steep");
            }
        }
        Arrays.sort(heights);
        int floor = Math.max(heights[heights.length / 2], water);
        for (Facing side : Facing.values()) {
            // Only the middle of each side: the same columns choose the entrance.
            Grid.Point point = grid.outside(side, MARGIN).get(0);
            int ground = terrain.column(point.x(), point.z()).ground();
            if (Math.abs(ground - floor) > settings.maxSlope() + 3) {
                return SiteKind.refused("next to a cliff");
            }
        }
        if (settings.apron() > 0) {
            Optional<String> around =
                    LevelLand.around(
                            terrain,
                            new LevelLand.Area(
                                    area.x(),
                                    area.z(),
                                    area.x() + area.width() - 1,
                                    area.z() + area.length() - 1),
                            settings.apron(),
                            floor,
                            settings.maxSlope(),
                            settings.maxWater());
            if (around.isPresent()) {
                return SiteKind.refused(around.get());
            }
        }
        int height = Math.min(area.maxHeight(), terrain.maxY() - floor);
        if (height < area.minHeight()) {
            return SiteKind.refused("no room below the build limit");
        }
        return new Spot(
                floor,
                height,
                grid.entrance(terrain, MARGIN, floor, random),
                grid.ground((x, z) -> terrain.column(x, z).ground(), floor));
    }
}
