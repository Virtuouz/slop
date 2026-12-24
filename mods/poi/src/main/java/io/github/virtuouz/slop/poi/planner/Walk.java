package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import java.util.BitSet;

/** Which spots a player who starts at the entrance can get to, picking up the keys on the way. */
final class Walk {
    private Walk() {}

    /**
     * @param secrets whether the player finds hidden ways
     * @param closed a connection that stays shut, or null
     */
    static BitSet reach(RoomMap map, boolean secrets, RoomMap.Connection closed) {
        BitSet reached = new BitSet();
        reached.set(map.entrance());
        boolean more = true;
        while (more) {
            more = false;
            for (RoomMap.Connection way : map.connections()) {
                if (way == closed
                        || way.mark() == RoomMap.Mark.SECRET && !secrets
                        || way.key().isPresent() && !reached.get(way.key().get())) {
                    continue;
                }
                // A shortcut can only be opened from its own side, and then that side is reached.
                boolean back = way.mark() != RoomMap.Mark.SHORTCUT;
                if (reached.get(way.from()) && !reached.get(way.to())) {
                    reached.set(way.to());
                    more = true;
                } else if (back && reached.get(way.to()) && !reached.get(way.from())) {
                    reached.set(way.from());
                    more = true;
                }
            }
        }
        return reached;
    }
}
