package io.github.virtuouz.slop.poi.planner.data;

import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import java.util.List;

/**
 * A spot as a condition sees it. "Ways" are those of the facts: without shortcuts, and hidden ones
 * only into spots that have no other.
 */
public interface Place {
    SpotFacts spot();

    /** The space of the spot's room, or null while there is none yet. */
    default Space space() {
        return null;
    }

    /**
     * A room as laid out, or as the layout step is about to lay it out.
     *
     * @param width blocks inside along x, and {@code length} along z
     * @param floor the storey: 0 is the entrance's, below it counts down
     * @param outerWall whether a side of it has the open air beyond
     * @param largest whether no room has more floor
     * @param top whether nothing is on a storey above it, and {@code bottom} below it
     */
    record Space(
            int width,
            int length,
            int height,
            int floor,
            boolean outerWall,
            boolean largest,
            boolean top,
            boolean bottom) {
        public Space(
                int width, int length, int height, int floor, boolean outerWall, boolean largest) {
            this(width, length, height, floor, outerWall, largest, false, false);
        }
    }

    /** Every spot, at the position of its id. */
    List<SpotFacts> all();

    /** Whether it is the end of the main route. */
    boolean goal();

    /** Connections from the spot to another along the ways. */
    int stepsTo(int other);

    /** Whether the room of another spot is one of these, ids or {@code #} tags. */
    boolean is(int other, List<String> rooms);

    /** Whether some way here passes through none of these rooms. */
    boolean reachableWithout(List<String> rooms);
}
