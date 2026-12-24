package io.github.virtuouz.slop.poi.planner.plan;

import java.util.List;
import java.util.Set;

/**
 * What the placement rules need to know about a spot. All of it is measured from the entrance.
 *
 * <p>"The way" to a spot uses open and locked connections. Shortcuts and hidden ways are not
 * counted, except for the hidden way into a spot that has no other.
 *
 * @param depth 0 at the entrance, 1 at the goal and beyond
 * @param roomsFromEntrance the fewest steps there; 0 for the entrance
 * @param passesThrough the spots that every way there leads through
 * @param deadEnd has one connection and isn't the entrance
 * @param behindLock every way there has a locked door
 * @param hidden only reached through a hidden way
 * @param neighbors over every connection, so their number is the number of doors
 */
public record SpotFacts(
        int spot,
        Zone zone,
        double depth,
        int roomsFromEntrance,
        Set<Integer> passesThrough,
        boolean mainRoute,
        boolean deadEnd,
        boolean inLoop,
        boolean behindLock,
        boolean hidden,
        List<Integer> neighbors) {
    public int doors() {
        return neighbors.size();
    }
}
