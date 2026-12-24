package io.github.virtuouz.slop.poi.site;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.planner.data.Fields;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** On an island over the void, with ground on all sides of the place. */
final class FloatingIslandSite implements SiteKind<FloatingIslandSite.Settings> {
    /**
     * @param maxSlope most blocks between the highest and lowest ground under the place
     * @param margin blocks of island wanted around it
     * @param thickness fewest solid blocks under the ground
     */
    record Settings(int maxSlope, int margin, int thickness) {}

    private static final Codec<Settings> SETTINGS =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Codec.intRange(0, 64)
                                                    .optionalFieldOf("max_slope", 4)
                                                    .forGetter(Settings::maxSlope),
                                            Codec.intRange(1, 32)
                                                    .optionalFieldOf("margin", 4)
                                                    .forGetter(Settings::margin),
                                            Codec.intRange(1, 64)
                                                    .optionalFieldOf("thickness", 3)
                                                    .forGetter(Settings::thickness))
                                    .apply(instance, Settings::new)));

    @Override
    public Codec<Settings> settings() {
        return SETTINGS;
    }

    @Override
    public Verdict judge(Footprint area, Terrain terrain, Settings settings, Random random) {
        Grid grid = new Grid(area);
        List<Grid.Point> points = grid.points();
        int[] heights = new int[points.size()];
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int i = 0; i < heights.length; i++) {
            Terrain.Column column = terrain.column(points.get(i).x(), points.get(i).z());
            int ground = column.ground();
            if (ground <= terrain.minY()) {
                return SiteKind.refused("over the void");
            }
            if (column.top() > ground) {
                return SiteKind.refused("a fluid on the island");
            }
            int under = ground - 1;
            while (under >= terrain.minY() && column.at(under) == Terrain.Cell.SOLID) {
                under--;
            }
            if (under < terrain.minY()) {
                return SiteKind.refused("not an island: solid to the bottom of the world");
            }
            if (ground - 1 - under < settings.thickness()) {
                return SiteKind.refused("the island is too thin");
            }
            heights[i] = ground;
            lowest = Math.min(lowest, ground);
            highest = Math.max(highest, ground);
            if (highest - lowest > settings.maxSlope()) {
                return SiteKind.refused("too steep");
            }
        }
        Arrays.sort(heights);
        int floor = heights[heights.length / 2];
        for (Facing side : Facing.values()) {
            for (Grid.Point point : grid.outside(side, settings.margin())) {
                int ground = terrain.column(point.x(), point.z()).ground();
                if (ground <= terrain.minY()
                        || Math.abs(ground - floor) > settings.maxSlope() + 3) {
                    return SiteKind.refused("too close to the island's edge");
                }
            }
        }
        int height = Math.min(area.maxHeight(), terrain.maxY() - floor);
        if (height < area.minHeight()) {
            return SiteKind.refused("no room below the build limit");
        }
        return new Spot(
                floor,
                height,
                grid.entrance(terrain, settings.margin(), floor, random),
                grid.ground((x, z) -> terrain.column(x, z).ground(), floor));
    }
}
