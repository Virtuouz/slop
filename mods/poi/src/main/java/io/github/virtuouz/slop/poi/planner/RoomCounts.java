package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import java.util.Map;
import java.util.TreeMap;

/** How many of each room a place of one purpose needs and can have. */
final class RoomCounts {
    private RoomCounts() {}

    /** The rooms that have to be there, by the purpose or by their own file. */
    static Map<String, Integer> needed(Purpose purpose, Map<String, RoomType> rooms) {
        Map<String, Integer> needed = new TreeMap<>();
        purpose.rooms()
                .required()
                .forEach(room -> needed.merge(room.id(), room.count(), Integer::sum));
        rooms.forEach((id, room) -> {
            if (room.count().min() > 0) {
                needed.merge(id, room.count().min(), Math::max);
            }
        });
        return needed;
    }

    /** The most spots that can be filled. Rare rooms only ever take the place of another. */
    static int most(Purpose purpose, Map<String, RoomType> rooms) {
        Map<String, Integer> most = new TreeMap<>(needed(purpose, rooms));
        purpose.rooms()
                .optional()
                .forEach(room -> most.put(room.id(), rooms.get(room.id()).count().max()));
        return (int) Math.min(Integer.MAX_VALUE, most.values().stream().mapToLong(i -> i).sum());
    }

    static int total(Map<String, Integer> counts) {
        return counts.values().stream().mapToInt(Integer::intValue).sum();
    }
}
