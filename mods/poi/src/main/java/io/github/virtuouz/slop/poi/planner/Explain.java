package io.github.virtuouz.slop.poi.planner;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.virtuouz.slop.poi.planner.data.Check;
import io.github.virtuouz.slop.poi.planner.data.Place;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Rule;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Says in plain words why a room stands where it does and what keeps it from other spots, and why
 * there is no plan. All of it is worked out afterwards from the plan and its recipe, so planning
 * records nothing for it.
 */
public final class Explain {
    /** The category rules, by their names. */
    private static final Map<String, String> DEFAULTS =
            Map.of(
                    "entrance_only", "an entrance room only stands at the entrance",
                    "not_at_entrance", "such a room is never in the entrance zone",
                    "not_a_way_to_public",
                            "nobody should have to walk through it to reach a public room",
                    "hidden_only", "a secret room only stands where the way in is hidden");

    private Explain() {}

    /**
     * Where a position of the plan is: the spot of the room around it, or a few words on what else
     * is there. Empty outside the place.
     */
    public record Here(Optional<Integer> spot, String words) {}

    public static Optional<Here> at(Plan plan, Pos pos) {
        for (Room room : plan.rooms()) {
            if (inside(room.box(), pos, 0)) {
                return Optional.of(new Here(Optional.of(room.spot()), ""));
            }
        }
        for (Stairs stairs : plan.stairs()) {
            if (inside(stairs.box(), pos, 0)) {
                return Optional.of(new Here(Optional.empty(), "You are on a flight of stairs."));
            }
        }
        for (Door door : plan.doors()) {
            if (inside(door.box(), pos, 0)
                    || door.passage().stream().anyMatch(box -> inside(box, pos, 0))) {
                return Optional.of(
                        new Here(
                                Optional.empty(),
                                "You are on the way from "
                                        + name(plan, door.from())
                                        + " to "
                                        + name(plan, door.to())
                                        + "."));
            }
        }
        // In a wall of a room: the room is what was meant.
        for (Room room : plan.rooms()) {
            if (inside(room.box(), pos, 1)) {
                return Optional.of(new Here(Optional.of(room.spot()), ""));
            }
        }
        return Optional.empty();
    }

    private static boolean inside(Box box, Pos pos, int around) {
        return pos.x() >= box.from().x() - around
                && pos.x() < box.from().x() + box.width() + around
                && pos.y() >= box.from().y() - around
                && pos.y() < box.from().y() + box.height() + around
                && pos.z() >= box.from().z() - around
                && pos.z() < box.from().z() + box.length() + around;
    }

    private static String name(Plan plan, int spot) {
        return plan.map().spots().get(spot).room().orElse("an empty spot") + " (spot " + spot + ")";
    }

    /** Every room of a plan. */
    public static List<String> plan(Recipe recipe, Plan plan) {
        List<String> lines = new ArrayList<>();
        for (RoomMap.Spot spot : plan.map().spots()) {
            if (spot.room().isPresent()) {
                lines.addAll(room(recipe, plan, spot.id()));
            }
        }
        return lines;
    }

    /**
     * @param recipe the place's, or null if its files are gone; then only the plan is told
     */
    public static List<String> room(Recipe recipe, Plan plan, int spot) {
        List<String> lines = new ArrayList<>();
        Optional<String> chosen = plan.map().spots().get(spot).room();
        if (chosen.isEmpty()) {
            return List.of("Spot " + spot + " has no room.");
        }
        String id = chosen.get();
        List<SpotFacts> facts = MapFacts.of(plan.map());
        SpotFacts fact = facts.get(spot);
        Optional<Room> laid = plan.rooms().stream().filter(r -> r.spot() == spot).findFirst();
        lines.add(
                "Spot "
                        + spot
                        + " is "
                        + id
                        + ", in the "
                        + zone(fact)
                        + " zone, "
                        + fact.roomsFromEntrance()
                        + (fact.roomsFromEntrance() == 1 ? " room" : " rooms")
                        + " from the entrance, with "
                        + doors(fact.doors())
                        + laid.map(r -> ", on floor " + r.floor()).orElse("")
                        + (fact.mainRoute() ? ", on the main route" : ", off the main route")
                        + ".");
        if (recipe == null
                || !recipe.rooms().keySet().containsAll(names(plan))
                || !recipe.id().equals(plan.poi())) {
            lines.add("  The data packs have changed since, so its rules can't be told.");
            return lines;
        }
        Placing placing = new Placing(recipe, plan.map(), facts);
        lines.add("  Why it is in the place: " + reason(recipe, id) + ".");
        RoomRules rules = placing.rules.get(id);
        // The files may have changed since it was planned.
        String broken = brokenAt(recipe, plan, placing, spot);
        lines.add(
                (broken == null
                                ? "  Its rules, all kept here: "
                                : "  Its rules as they are now, not all kept here: ")
                        + (rules.requires().isEmpty()
                                ? "none"
                                : words(rules.requires(), recipe, id)));
        Place place = placing.at(spot, laid.map(r -> space(plan, r)).orElse(null));
        String liked =
                rules.prefers().stream()
                        .filter(p -> p.rules().stream().allMatch(r -> r.check().holds(place)))
                        .map(p ->
                                p.rules().stream()
                                                .map(Explain::words)
                                                .collect(Collectors.joining(" and "))
                                        + " (weight "
                                        + number(p.weight())
                                        + ")")
                        .collect(Collectors.joining("; "));
        if (!liked.isEmpty()) {
            lines.add("  It preferred this spot: " + liked);
        }
        lines.addAll(elsewhere(recipe, plan, placing, spot));
        return lines;
    }

    private static java.util.Set<String> names(Plan plan) {
        return plan.map().spots().stream()
                .flatMap(s -> s.room().stream())
                .collect(Collectors.toSet());
    }

    /** What keeps the room of one spot from each of the others. */
    private static List<String> elsewhere(Recipe recipe, Plan plan, Placing placing, int spot) {
        String room = placing.rooms[spot];
        Map<String, List<Integer>> refused = new LinkedHashMap<>();
        List<Integer> free = new ArrayList<>();
        for (int other = 0; other < placing.rooms.length; other++) {
            if (other == spot) {
                continue;
            }
            String why = refusedAt(recipe, plan, placing, spot, other);
            if (why == null) {
                free.add(other);
            } else {
                refused.computeIfAbsent(why, w -> new ArrayList<>()).add(other);
            }
        }
        List<String> lines = new ArrayList<>();
        if (!refused.isEmpty()) {
            lines.add("  Rules that keep " + room + " from other spots:");
            refused.forEach((why, spots) -> lines.add("    " + spots(spots) + ": " + why));
        }
        if (!free.isEmpty()) {
            lines.add(
                    "  No rule keeps it from "
                            + spots(free)
                            + "; the dice gave it this one (another room may have needed those).");
        }
        return lines;
    }

    /** Asked as if the two spots had swapped their rooms. */
    private static String refusedAt(
            Recipe recipe, Plan plan, Placing placing, int spot, int other) {
        String room = placing.rooms[spot];
        RoomType type = recipe.rooms().get(room);
        SpotFacts fact = placing.facts.get(other);
        if (fact.doors() > type.maxDoors()) {
            return "it takes at most "
                    + doors(type.maxDoors())
                    + " and the spot has more (max_doors)";
        }
        String displaced = placing.rooms[other];
        placing.rooms[other] = room;
        placing.rooms[spot] = displaced;
        try {
            String own = brokenAt(recipe, plan, placing, other);
            if (own != null) {
                return own;
            }
            for (int third = 0; third < placing.rooms.length; third++) {
                if (third == spot || third == other || placing.rooms[third] == null) {
                    continue;
                }
                String broken = placing.broken(third);
                if (broken != null) {
                    return "moving it there would break a rule of "
                            + placing.rooms[third]
                            + ": "
                            + words(
                                    broken,
                                    placing.rules.get(placing.rooms[third]).requires().get(broken),
                                    recipe,
                                    placing.rooms[third]);
                }
            }
            String back = displaced == null ? null : brokenAt(recipe, plan, placing, spot);
            return back == null
                    ? null
                    : "the " + displaced + " there couldn't swap with it: " + back;
        } finally {
            placing.rooms[spot] = room;
            placing.rooms[other] = displaced;
        }
    }

    /** The first rule of the room on a spot that doesn't hold there, in words, or null. */
    private static String brokenAt(Recipe recipe, Plan plan, Placing placing, int spot) {
        String room = placing.rooms[spot];
        Optional<Room> laid = plan.rooms().stream().filter(r -> r.spot() == spot).findFirst();
        Place place = placing.at(spot, laid.map(r -> space(plan, r)).orElse(null));
        for (var rule : placing.rules.get(room).requires().entrySet()) {
            Check check = rule.getValue().check();
            // A room's size is made for it, so only the floor of another space says anything.
            if (check.looks() != Check.Looks.AT_THE_ROOM && !check.holds(place)) {
                return words(rule.getKey(), rule.getValue(), recipe, room);
            }
        }
        return null;
    }

    private static Place.Space space(Plan plan, Room room) {
        int area = room.box().width() * room.box().length();
        return new Place.Space(
                room.box().width(),
                room.box().length(),
                room.box().height(),
                room.floor(),
                !room.outer().isEmpty(),
                plan.rooms().stream().allMatch(r -> r.box().width() * r.box().length() <= area),
                Writer.top(room, plan.rooms()),
                Writer.bottom(room, plan.rooms()));
    }

    /**
     * Why a seed gave no plan: what each attempt ran into, and for the last map which rules refuse
     * each room at which spots.
     *
     * @param reasons of the failed attempts, in order
     * @param map as far as the last attempt got
     */
    public static List<String> failure(Recipe recipe, List<String> reasons, RoomMap map) {
        List<String> lines = new ArrayList<>();
        Map<String, Integer> counted = new LinkedHashMap<>();
        reasons.forEach(reason -> counted.merge(reason, 1, Integer::sum));
        counted.forEach((reason, times) ->
                lines.add("  " + times + " of " + reasons.size() + " attempts: " + reason));
        if (map.spots().isEmpty()) {
            lines.add("  No attempt got as far as a room map.");
            return lines;
        }
        // Without the rooms, so that only what the map itself says is asked.
        RoomMap empty =
                new RoomMap(
                        map.spots().stream()
                                .map(s -> new RoomMap.Spot(s.id(), Optional.empty()))
                                .toList(),
                        map.connections(),
                        map.route());
        Placing placing = new Placing(recipe, empty, MapFacts.of(empty));
        lines.add("  The last room map has " + map.spots().size() + " spots:");
        for (SpotFacts fact : placing.facts) {
            lines.add(
                    "    spot "
                            + fact.spot()
                            + ": "
                            + zone(fact)
                            + " zone, "
                            + doors(fact.doors())
                            + (fact.mainRoute() ? ", main route" : "")
                            + (fact.hidden() ? ", hidden" : ""));
        }
        lines.add("  What the map alone says about each room (rules about neighbors come on top):");
        recipe.rooms()
                .keySet()
                .forEach(room -> {
                    Map<String, List<Integer>> refused = new LinkedHashMap<>();
                    List<Integer> free = new ArrayList<>();
                    for (int spot = 0; spot < placing.rooms.length; spot++) {
                        String why = placing.refusal(room, spot);
                        if (why == null) {
                            free.add(spot);
                        } else {
                            Rule rule = placing.rules.get(room).requires().get(why);
                            refused.computeIfAbsent(
                                            rule == null ? why : words(why, rule, recipe, room),
                                            w -> new ArrayList<>())
                                    .add(spot);
                        }
                    }
                    lines.add("    " + room + ": " + (free.isEmpty() ? "no spot" : spots(free)));
                    refused.forEach(
                            (why, spots) -> lines.add("      not " + spots(spots) + ": " + why));
                });
        return lines;
    }

    private static String reason(Recipe recipe, String room) {
        for (var needed : recipe.purpose().rooms().required()) {
            if (needed.id().equals(room)) {
                return "the purpose requires " + needed.count() + " of it";
            }
        }
        for (Weighted choice : recipe.purpose().rooms().rare()) {
            if (choice.id().equals(room)) {
                return "a rare room of the purpose (weight " + choice.weight() + ")";
            }
        }
        if (recipe.rooms().get(room).count().min() > 0) {
            return "its file says there are at least " + recipe.rooms().get(room).count().min();
        }
        return "an optional room of the purpose, drawn by its weight";
    }

    private static String words(Map<String, Rule> rules, Recipe recipe, String room) {
        return rules.entrySet().stream()
                .map(e -> words(e.getKey(), e.getValue(), recipe, room))
                .collect(Collectors.joining("; "));
    }

    /** A rule with where it comes from. */
    private static String words(String name, Rule rule, Recipe recipe, String room) {
        String category = DEFAULTS.get(name);
        if (category != null) {
            return category + " (" + name + ")";
        }
        return words(rule) + (name.startsWith("the purpose's ") ? " (the purpose's rule)" : "");
    }

    static String words(Rule rule) {
        JsonElement value = rule.value();
        return switch (rule.name()) {
            case "zone" -> "in the " + list(value, " or ") + " zone";
            case "depth" -> "at a depth " + range(value) + " (0 entrance, 1 goal)";
            case "rooms_from_entrance" -> "rooms from the entrance " + range(value);
            case "doors" -> "number of doors " + range(value);
            case "floor" -> "floor " + range(value);
            case "area" -> "floor area " + range(value);
            case "height" -> "height " + range(value);
            case "main_route" -> flag(value, "on", "off") + " the main route";
            case "end_of_main_route" -> flag(value, "at", "not at") + " the end of the main route";
            case "dead_end" -> flag(value, "a dead end", "not a dead end");
            case "in_loop" -> flag(value, "in a loop", "in no loop");
            case "behind_lock" -> flag(value, "behind a lock", "not behind a lock");
            case "hidden" -> flag(value, "hidden", "not hidden");
            case "passed_through" ->
                    flag(value, "on the way to another room", "on the way to no other room");
            case "way_to_public" ->
                    flag(value, "on the way to a public room", "on no way to a public room");
            case "outer_wall" -> flag(value, "with", "without") + " an outer wall";
            case "largest_room" -> flag(value, "the largest room", "not the largest room");
            case "next_to" -> "next to " + list(value, " or ");
            case "not_next_to" -> "not next to " + list(value, " or ");
            case "reached_through" -> "only reached through " + list(value, " or ");
            case "not_reached_through" -> "reachable without passing " + list(value, " or ");
            case "after" -> "further from the entrance than " + list(value, " or ");
            case "near" -> {
                JsonObject near = value.getAsJsonObject();
                yield "at most "
                        + near.get("max").getAsInt()
                        + " connections from "
                        + list(near.get("rooms"), " or ");
            }
            default -> rule.toString();
        };
    }

    private static String flag(JsonElement value, String yes, String no) {
        return value.getAsBoolean() ? yes : no;
    }

    private static String list(JsonElement value, String with) {
        if (!value.isJsonArray()) {
            return value.getAsString();
        }
        return StreamSupport.stream(value.getAsJsonArray().spliterator(), false)
                .map(JsonElement::getAsString)
                .collect(Collectors.joining(with));
    }

    private static String range(JsonElement value) {
        JsonObject range = value.getAsJsonObject();
        if (range.has("min") && range.has("max")) {
            return "from "
                    + range.get("min").getAsString()
                    + " to "
                    + range.get("max").getAsString();
        }
        if (range.has("min")) {
            return "at least " + range.get("min").getAsString();
        }
        return range.has("max") ? "at most " + range.get("max").getAsString() : "any";
    }

    private static String zone(SpotFacts fact) {
        return fact.zone().name().toLowerCase(Locale.ROOT);
    }

    private static String doors(int count) {
        return count + (count == 1 ? " door" : " doors");
    }

    private static String spots(List<Integer> spots) {
        return (spots.size() == 1 ? "spot " : "spots ")
                + spots.stream().map(String::valueOf).collect(Collectors.joining(", "));
    }

    private static String number(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }
}
