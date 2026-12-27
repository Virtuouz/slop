package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Check;
import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Place;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Rule;
import io.github.virtuouz.slop.poi.planner.data.Size;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import java.util.ArrayList;
import java.util.List;

/**
 * What the rooms ask of the layout: their sizes, and those of their rules and preferences that can
 * only be told once there is a floor or a room.
 */
final class LayoutRules {
    /** For a spot that no step gave a room. */
    private static final Size PLAIN =
            new Size(new IntRange(3, 7), new IntRange(3, 7), new IntRange(3, 5));

    private final Placing placing;
    private final Size[] size;
    private final List<List<Rule>> floor = new ArrayList<>();
    private final List<List<Rule>> room = new ArrayList<>();
    private final List<List<Rule.Preference>> prefers = new ArrayList<>();

    LayoutRules(Recipe recipe, RoomMap map, List<SpotFacts> facts) {
        placing = new Placing(recipe, map, facts);
        size = new Size[map.spots().size()];
        for (int spot = 0; spot < size.length; spot++) {
            String id = map.spots().get(spot).room().orElse(null);
            RoomType type = id == null ? null : recipe.rooms().get(id);
            size[spot] = type == null ? PLAIN : type.size();
            RoomRules rules = type == null ? null : placing.rules.get(id);
            floor.add(rules == null ? List.of() : of(rules, Check.Looks.AT_THE_FLOOR));
            room.add(rules == null ? List.of() : of(rules, Check.Looks.AT_THE_ROOM));
            prefers.add(
                    rules == null
                            ? List.of()
                            : rules.prefers().stream()
                                    .filter(preference ->
                                            preference.rules().stream().anyMatch(LayoutRules::late))
                                    .toList());
        }
    }

    private static List<Rule> of(RoomRules rules, Check.Looks looks) {
        return rules.requires().values().stream()
                .filter(rule -> rule.check().looks() == looks)
                .toList();
    }

    private static boolean late(Rule rule) {
        return rule.check().looks() == Check.Looks.AT_THE_FLOOR
                || rule.check().looks() == Check.Looks.AT_THE_ROOM;
    }

    Size size(int spot) {
        return size[spot];
    }

    /**
     * @param top whether nothing is above the room, and {@code bottom} below it
     */
    boolean onFloor(int spot, int level, boolean top, boolean bottom) {
        if (floor.get(spot).isEmpty()) {
            return true;
        }
        Place place = placing.at(spot, new Place.Space(0, 0, 0, level, false, false, top, bottom));
        return floor.get(spot).stream().allMatch(rule -> rule.check().holds(place));
    }

    /** Whether the room's size and walls are as its rules want them. */
    boolean allows(int spot, Place.Space space) {
        if (room.get(spot).isEmpty()) {
            return true;
        }
        Place place = placing.at(spot, space);
        return room.get(spot).stream().allMatch(rule -> rule.check().holds(place));
    }

    boolean ruled(int spot) {
        return !room.get(spot).isEmpty();
    }

    /** Whether it has to be the largest room. */
    boolean largest(int spot) {
        return room.get(spot).stream()
                .anyMatch(
                        rule -> rule.name().equals("largest_room") && rule.value().getAsBoolean());
    }

    boolean prefersSomething(int spot) {
        return !prefers.get(spot).isEmpty();
    }

    /** The weight of the preferences about floor and room that hold. */
    double liked(int spot, Place.Space space) {
        if (prefers.get(spot).isEmpty()) {
            return 0;
        }
        Place place = placing.at(spot, space);
        double weight = 0;
        for (Rule.Preference preference : prefers.get(spot)) {
            if (preference.rules().stream().allMatch(rule -> rule.check().holds(place))) {
                weight += preference.weight();
            }
        }
        return weight;
    }
}
