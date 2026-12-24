package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Rule;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everything that holds for one room in one kind of place: its category's rules that it doesn't
 * lift, its own, and those the purpose adds. A purpose can only add.
 *
 * @param requires by how they are named in messages
 */
record RoomRules(Map<String, Rule> requires, List<Rule.Preference> prefers) {
    static RoomRules of(String id, RoomType room, Purpose purpose, Map<String, Set<String>> tags) {
        Map<String, Rule> requires = new LinkedHashMap<>();
        room.category()
                .defaults()
                .forEach((name, rule) -> {
                    if (!room.lifts().contains(name)) {
                        requires.put(name, rule);
                    }
                });
        room.requires().forEach(rule -> requires.put("requires " + rule, rule));
        List<Rule.Preference> prefers = new ArrayList<>(room.prefers());
        for (Purpose.Added added : purpose.rules()) {
            if (matches(id, added.rooms(), tags)) {
                added.requires().forEach(rule -> requires.put("the purpose's " + rule, rule));
                prefers.addAll(added.prefers());
            }
        }
        return new RoomRules(requires, prefers);
    }

    static boolean matches(String id, List<String> rooms, Map<String, Set<String>> tags) {
        for (String ref : rooms) {
            if (ref.startsWith("#")
                    ? tags.getOrDefault(ref.substring(1), Set.of()).contains(id)
                    : ref.equals(id)) {
                return true;
            }
        }
        return false;
    }
}
