package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Size;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;

/** How big the room of a spot may be, inside its walls. */
@FunctionalInterface
public interface RoomSizes {
    Size of(Recipe recipe, RoomMap map, int spot);

    /**
     * The size of the room type the spot was given. A spot without one is a stand-in: the goal and
     * spots with many ways are larger than the rest.
     */
    RoomSizes OF_TYPE =
            (recipe, map, spot) -> {
                RoomType type =
                        map.spots().get(spot).room().map(recipe.rooms()::get).orElse(null);
                if (type != null) {
                    return type.size();
                }
                long ways =
                        map.connections().stream()
                                .filter(way -> way.from() == spot || way.to() == spot)
                                .count();
                IntRange side =
                        spot == map.goal() || ways > 3 ? new IntRange(5, 9) : new IntRange(3, 7);
                return new Size(side, side, new IntRange(3, 5));
            };
}
