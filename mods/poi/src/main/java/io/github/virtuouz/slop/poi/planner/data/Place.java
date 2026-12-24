package io.github.virtuouz.slop.poi.planner.data;

import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import java.util.List;

/**
 * A spot as a condition sees it. "Ways" are those of the facts: without shortcuts, and hidden ones
 * only into spots that have no other.
 */
public interface Place {
    SpotFacts spot();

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
