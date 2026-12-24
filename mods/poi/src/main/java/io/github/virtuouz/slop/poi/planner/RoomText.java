package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Rule;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Says why each room of a plan stands where it does: what holds there, what was preferred, and what
 * keeps it from the other spots. Works from the plan alone, so also for a saved one.
 */
public final class RoomText {
    private RoomText() {}

    public static String explain(Recipe recipe, RoomMap map) {
        Placing placing = new Placing(recipe, map, MapFacts.of(map));
        Map<String, Integer> needed = RoomCounts.needed(recipe.purpose(), recipe.rooms());
        StringBuilder text = new StringBuilder();
        for (int spot = 0; spot < placing.rooms.length; spot++) {
            String room = placing.rooms[spot];
            if (room == null) {
                continue;
            }
            SpotFacts fact = placing.facts.get(spot);
            text.append(spot)
                    .append(' ')
                    .append(room)
                    .append(needed.containsKey(room) ? " (needed)" : "")
                    .append(": ")
                    .append(fact.zone().name().toLowerCase(Locale.ROOT))
                    .append(String.format(Locale.ROOT, " %.2f, ", fact.depth()))
                    .append(fact.doors())
                    .append(" doors");
            line(text, "rules", placing.rules.get(room).requires().keySet().stream());
            line(
                    text,
                    "preferred",
                    placing.preferred(room, spot).stream().map(RoomText::preference));
            // The spots that the map alone rules out, by what rules them out.
            Map<String, String> elsewhere = new TreeMap<>();
            for (int other = 0; other < placing.rooms.length; other++) {
                String why = other == spot ? null : placing.refusal(room, other);
                if (why != null) {
                    elsewhere.merge(why, String.valueOf(other), (a, b) -> a + " " + b);
                }
            }
            line(
                    text,
                    "not at",
                    elsewhere.entrySet().stream()
                            .map(entry -> entry.getValue() + " (" + entry.getKey() + ")"));
            text.append('\n');
        }
        return text.toString();
    }

    private static String preference(Rule.Preference preference) {
        return preference.rules().stream().map(Rule::toString).collect(Collectors.joining(" and "))
                + " +"
                + preference.weight();
    }

    private static void line(
            StringBuilder text, String title, java.util.stream.Stream<String> parts) {
        String all = parts.collect(Collectors.joining(", "));
        if (!all.isEmpty()) {
            text.append("\n    ").append(title).append(": ").append(all);
        }
    }
}
