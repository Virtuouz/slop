package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Locale;

/**
 * A map as text, for debugging. The spots hang under the one they are first reached from; {@code *}
 * marks the main route. Connections that aren't part of that tree follow at the end.
 */
public final class MapText {
    private MapText() {}

    public static String draw(RoomMap map) {
        if (map.spots().isEmpty()) {
            return "";
        }
        List<SpotFacts> facts = MapFacts.of(map);
        List<RoomMap.Connection> others = new ArrayList<>(map.connections());
        StringBuilder text = new StringBuilder();
        BitSet drawn = new BitSet();
        drawn.set(map.entrance());
        line(text, map, facts, map.entrance());
        under(text, map, facts, map.entrance(), "", others, drawn);
        for (RoomMap.Connection way : others) {
            text.append("+ ")
                    .append(way.from())
                    .append(" - ")
                    .append(way.to())
                    .append(mark(way))
                    .append('\n');
        }
        return text.toString();
    }

    private static void under(
            StringBuilder text,
            RoomMap map,
            List<SpotFacts> facts,
            int spot,
            String indent,
            List<RoomMap.Connection> others,
            BitSet drawn) {
        // A child is one step further in, reached by the connection that led to it first.
        List<RoomMap.Connection> children = new ArrayList<>();
        for (RoomMap.Connection way : map.connections()) {
            if (way.from() == spot
                    && way.mark() != RoomMap.Mark.SHORTCUT
                    && !drawn.get(way.to())
                    && facts.get(way.to()).roomsFromEntrance()
                            == facts.get(spot).roomsFromEntrance() + 1) {
                drawn.set(way.to());
                children.add(way);
                others.remove(way);
            }
        }
        for (int i = 0; i < children.size(); i++) {
            RoomMap.Connection way = children.get(i);
            boolean last = i == children.size() - 1;
            text.append(indent).append(last ? "`-" : "|-").append(mark(way)).append(' ');
            line(text, map, facts, way.to());
            under(text, map, facts, way.to(), indent + (last ? "   " : "|  "), others, drawn);
        }
    }

    private static String mark(RoomMap.Connection way) {
        return switch (way.mark()) {
            case OPEN -> "";
            case LOCKED -> " [locked, key in " + way.key().map(String::valueOf).orElse("?") + "]";
            case SECRET -> " [hidden]";
            case SHORTCUT -> " [shortcut from " + way.from() + "]";
        };
    }

    private static void line(StringBuilder text, RoomMap map, List<SpotFacts> facts, int spot) {
        SpotFacts fact = facts.get(spot);
        text.append(spot)
                .append(map.route().contains(spot) ? "*" : "")
                .append(' ')
                .append(fact.zone().name().toLowerCase(Locale.ROOT))
                .append(String.format(Locale.ROOT, " %.2f", fact.depth()));
        // Without the namespace, to keep the picture readable.
        map.spots()
                .get(spot)
                .room()
                .ifPresent(room -> text.append(' ').append(room.substring(room.indexOf(':') + 1)));
        text.append('\n');
    }
}
