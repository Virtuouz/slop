package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Shape;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A main route and a number of side branches that a purpose and a shape both allow.
 *
 * @param route spots on the main route
 * @param branches side branches
 * @param extra the fewest and most spots that all branches have together
 */
record MapSize(int route, int branches, IntRange extra) {
    /** Every one there is. The counts alone never make planning fail. */
    static List<MapSize> options(Purpose purpose, Map<String, RoomType> types, Shape full) {
        Shape shape = limited(full, types);
        IntRange count = purpose.roomCount();
        int fewest = Math.max(count.min(), RoomCounts.total(RoomCounts.needed(purpose, types)));
        IntRange rooms =
                new IntRange(count.min(), Math.min(count.max(), RoomCounts.most(purpose, types)));
        int longest =
                Math.min(Math.min(purpose.routeLength().max(), shape.maxDepth() + 1), rooms.max());
        IntRange length = shape.branchLength();
        List<MapSize> options = new ArrayList<>();
        for (int route = purpose.routeLength().min(); route <= longest; route++) {
            int most = Math.min(purpose.branches().max(), freeDoors(shape, route));
            for (int branches = purpose.branches().min(); branches <= most; branches++) {
                int low = Math.max(branches * length.min(), fewest - route);
                int high = Math.min(branches * length.max(), rooms.max() - route);
                if (low <= high) {
                    options.add(new MapSize(route, branches, new IntRange(low, high)));
                }
            }
        }
        return options;
    }

    /** No spot gets more doors than some room of the place can have. */
    static Shape limited(Shape shape, Map<String, RoomType> types) {
        return shape.limitedTo(
                types.values().stream().mapToInt(RoomType::maxDoors).max().orElse(1));
    }

    /** How many branches can start, at most. Branches from branches add their own doors. */
    private static int freeDoors(Shape shape, int route) {
        // Every spot but the goal, and the entrance has no door behind it.
        int spots = route - 1;
        int hubs = Math.min(shape.hubs().max(), spots);
        int ofHubs = hubs * Math.max(0, shape.hubDoors() - 2);
        return switch (shape.branchFrom()) {
            case HUBS -> ofHubs;
            case ROUTE ->
                    ofHubs
                            + (spots - hubs) * Math.max(0, shape.doors() - 2)
                            + (shape.doors() > 1 ? 1 : 0);
            case ANYWHERE -> Integer.MAX_VALUE;
        };
    }
}
