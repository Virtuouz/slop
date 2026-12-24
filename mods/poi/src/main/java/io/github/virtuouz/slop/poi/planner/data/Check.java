package io.github.virtuouz.slop.poi.planner.data;

import java.util.List;

/** One condition on where a room may stand, with its values read. */
public interface Check {
    /** What it looks at, which says when it can be decided while rooms are still being placed. */
    enum Looks {
        /** Only the spot and the map. */
        AT_THE_MAP,
        /** For rooms that have to be there. More of them never break it. */
        FOR_ROOMS,
        /** For rooms that must not be there. More of them never mend it. */
        AGAINST_ROOMS,
        /** The storey, which the layout step chooses. Never true before it does. */
        AT_THE_FLOOR,
        /** The room's size and walls, which the layout step makes. Never true before it does. */
        AT_THE_ROOM
    }

    boolean holds(Place place);

    default Looks looks() {
        return Looks.AT_THE_MAP;
    }

    /**
     * The rooms and room tags it names. A condition may only ask {@link Place#is} and {@link
     * Place#reachableWithout} about these.
     */
    default List<String> rooms() {
        return List.of();
    }
}
