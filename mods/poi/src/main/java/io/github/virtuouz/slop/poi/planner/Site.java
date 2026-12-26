package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Damage.Climate;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import java.util.List;

/**
 * Where a place may be built, in blocks and free of the game's classes. Positions count from the
 * site's corner with the lowest x and z.
 *
 * @param kind one of the kinds a {@code poi} file can name
 * @param entrance the side the way in should face
 * @param ground the ground's height for every column, row by row along x, or empty for flat ground
 *     at 0
 * @param dimension the id of the dimension, or empty if it isn't known
 * @param climate what can settle or grow here, sampled at the middle of the site
 */
public record Site(
        String kind,
        int width,
        int length,
        int height,
        Facing entrance,
        List<Integer> ground,
        String dimension,
        Climate climate) {
    public Site(
            String kind,
            int width,
            int length,
            int height,
            Facing entrance,
            List<Integer> ground,
            String dimension) {
        this(kind, width, length, height, entrance, ground, dimension, Climate.MILD);
    }

    public Site(
            String kind, int width, int length, int height, Facing entrance, List<Integer> ground) {
        this(kind, width, length, height, entrance, ground, "");
    }

    public Site {
        if (dimension.equals("minecraft:the_nether")) {
            climate = Climate.NETHER;
        }
        ground = List.copyOf(ground);
        if (!ground.isEmpty() && ground.size() != width * length) {
            throw new IllegalArgumentException("The ground doesn't cover the site");
        }
    }

    public int groundAt(int x, int z) {
        return ground.isEmpty() ? 0 : ground.get(z * width + x);
    }
}
