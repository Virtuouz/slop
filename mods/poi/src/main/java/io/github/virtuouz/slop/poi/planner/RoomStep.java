package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Rule;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Gives every spot of the map a room. After each room it looks at what is still possible
 * everywhere, and goes on where there is the least choice: a spot with one possible room, else the
 * room that has to be there with the fewest spots to spare, else the spot with the fewest rooms. A
 * dead end takes it back a step. No rule is ever dropped.
 */
public final class RoomStep implements Step {
    public static final String NAME = "rooms";

    /** Rooms put somewhere before giving up on a map, so that no data pack can hang the server. */
    private static final int TRIES = 2000;

    /** A search that has tried this many starts over, in another order. */
    private static final int TRIES_PER_START = 200;

    private static final String NOT_NEEDED = ": no more of it are needed";

    /** A rare room of weight 1 is in one place of this many. */
    private static final int RARE = 10;

    /** How much sooner a place that has a rare room uses it than any other. */
    private static final int RARE_PULL = 20;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Set<Key<?>> inputs() {
        return Set.of(Key.ROOM_MAP, Key.SPOT_FACTS);
    }

    @Override
    public Set<Key<?>> outputs() {
        return Set.of(Key.ROOM_MAP);
    }

    @Override
    public Optional<String> run(StepContext context) {
        Recipe recipe = context.recipe();
        Placing placing =
                new Placing(recipe, context.get(Key.ROOM_MAP), context.get(Key.SPOT_FACTS));
        Search search = new Search(placing, context);
        if (!search.run()) {
            return Optional.of(search.reason());
        }
        context.put(Key.ROOM_MAP, placing.filled());
        return Optional.empty();
    }

    private static final class Search {
        private final Placing placing;
        private final Random random;
        private final Map<String, Integer> needed;

        /** What fills the remaining spots, with its weight. */
        private final Map<String, Double> fill = new LinkedHashMap<>();

        private final Map<String, Integer> most = new TreeMap<>();
        private final Map<String, Integer> used = new TreeMap<>();

        /** How often each kind of dead end was met. */
        private final Map<String, Integer> deadEnds = new TreeMap<>();

        /** Why the map alone rules a room out at a spot, or the empty text if it doesn't. */
        private final Map<String, String[]> ofMap = new LinkedHashMap<>();

        private final List<String> all;
        private int tries;
        private int ofStart;

        Search(Placing placing, StepContext context) {
            this.placing = placing;
            this.random = context.random();
            Recipe recipe = placing.recipe;
            needed = RoomCounts.needed(recipe.purpose(), recipe.rooms());
            recipe.rooms().forEach((id, room) -> most.put(id, room.count().max()));
            for (Weighted room : recipe.purpose().rooms().optional()) {
                fill.put(room.id(), (double) room.weight());
            }
            // Which rare rooms a place has doesn't change when its map is drawn again.
            Random steady = context.steadyRandom();
            for (Weighted room : recipe.purpose().rooms().rare()) {
                if (steady.nextInt(RARE) < room.weight() && !fill.containsKey(room.id())) {
                    fill.put(room.id(), (double) RARE_PULL);
                    most.merge(
                            room.id(), Math.max(1, needed.getOrDefault(room.id(), 0)), Math::min);
                }
            }
            all =
                    Stream.concat(needed.keySet().stream(), fill.keySet().stream())
                            .distinct()
                            .toList();
            for (String room : all) {
                String[] refusals = new String[placing.rooms.length];
                for (int spot = 0; spot < refusals.length; spot++) {
                    String why = placing.refusal(room, spot);
                    refusals[spot] = why == null ? "" : why;
                }
                ofMap.put(room, refusals);
            }
            placing.mayStillGet = this::mayStillGet;
        }

        private boolean mayStillGet(int spot, List<String> wanted) {
            for (String room : all) {
                if (used.getOrDefault(room, 0) < most.get(room)
                        && (missing(room) > 0 || fill.containsKey(room))
                        && ofMap.get(room)[spot].isEmpty()
                        && RoomRules.matches(room, wanted, placing.recipe.roomTags())) {
                    return true;
                }
            }
            return false;
        }

        boolean run() {
            // Every start that ends before its limit has seen all there is.
            while (tries < TRIES) {
                ofStart = 0;
                if (place()) {
                    return true;
                }
                if (ofStart <= TRIES_PER_START) {
                    return false;
                }
            }
            return false;
        }

        private int missing(String room) {
            return Math.max(0, needed.getOrDefault(room, 0) - used.getOrDefault(room, 0));
        }

        /** Why the room can't go on the empty spot now, or null. */
        private String refusal(String room, int spot) {
            boolean stillNeeded = missing(room) > 0;
            if (!stillNeeded && !fill.containsKey(room)) {
                return room + NOT_NEEDED;
            }
            if (used.getOrDefault(room, 0) >= most.get(room)) {
                return room + ": count " + most.get(room);
            }
            if (!ofMap.get(room)[spot].isEmpty()) {
                return room + ": " + ofMap.get(room)[spot];
            }
            // A room that has to be there is never hidden; more of it than that may be.
            if (!fill.containsKey(room) && placing.facts.get(spot).hidden()) {
                return room + ": required rooms are never hidden";
            }
            return placing.clash(room, spot);
        }

        private boolean place() {
            int spots = placing.rooms.length;
            // Using up a room can take away what an earlier one was still waiting for.
            for (int spot = 0; spot < spots; spot++) {
                String why = placing.rooms[spot] == null ? null : placing.broken(spot);
                if (why != null) {
                    deadEnds.merge(placing.rooms[spot] + ": " + why, 1, Integer::sum);
                    return false;
                }
            }
            List<List<String>> domains = new ArrayList<>(spots);
            int tightest = -1;
            for (int spot = 0; spot < spots; spot++) {
                List<String> domain = new ArrayList<>();
                if (placing.rooms[spot] == null) {
                    for (String room : all) {
                        if (refusal(room, spot) == null) {
                            domain.add(room);
                        }
                    }
                    if (domain.isEmpty()) {
                        noRoomFor(spot);
                        return false;
                    }
                    if (tightest < 0 || domain.size() < domains.get(tightest).size()) {
                        tightest = spot;
                    }
                }
                domains.add(domain);
            }
            // The room that is still needed and has the fewest spots to spare.
            String room = null;
            List<Integer> possible = List.of();
            int spare = Integer.MAX_VALUE;
            for (String needs : needed.keySet()) {
                int missing = missing(needs);
                if (missing == 0) {
                    continue;
                }
                List<Integer> open =
                        IntStream.range(0, spots)
                                .filter(spot -> domains.get(spot).contains(needs))
                                .filter(spot -> !placing.facts.get(spot).hidden())
                                .boxed()
                                .toList();
                if (open.size() < missing) {
                    noSpotFor(needs, missing, open.size());
                    return false;
                }
                if (open.size() - missing < spare) {
                    spare = open.size() - missing;
                    room = needs;
                    possible = open;
                }
            }
            if (tightest < 0) {
                return true;
            }
            if (room != null && domains.get(tightest).size() > 1) {
                String chosen = room;
                for (int spot : shuffled(possible, spot -> pull(chosen, spot))) {
                    if (attempt(chosen, spot)) {
                        return true;
                    }
                }
                return false;
            }
            int here = tightest;
            for (String chosen :
                    shuffled(
                            domains.get(here),
                            other -> fill.getOrDefault(other, 1.0) * pull(other, here))) {
                if (attempt(chosen, here)) {
                    return true;
                }
            }
            return false;
        }

        private boolean attempt(String room, int spot) {
            tries++;
            if (tries > TRIES || ++ofStart > TRIES_PER_START) {
                return false;
            }
            placing.rooms[spot] = room;
            used.merge(room, 1, Integer::sum);
            if (place()) {
                return true;
            }
            placing.rooms[spot] = null;
            used.merge(room, -1, Integer::sum);
            return false;
        }

        private void noRoomFor(int spot) {
            SpotFacts fact = placing.facts.get(spot);
            deadEnds.merge(
                    "no room fits a spot in the "
                            + fact.zone().name().toLowerCase(Locale.ROOT)
                            + " zone with "
                            + fact.doors()
                            + " doors ("
                            + all.stream()
                                    .map(room -> refusal(room, spot))
                                    // Rooms that were only needed, and are all placed, say little.
                                    .filter(why -> !why.endsWith(NOT_NEEDED))
                                    .distinct()
                                    .collect(Collectors.joining(", "))
                            + ")",
                    1,
                    Integer::sum);
        }

        private void noSpotFor(String room, int missing, int open) {
            // What keeps it from most of the other empty spots.
            Map<String, Integer> why = new TreeMap<>();
            for (int spot = 0; spot < placing.rooms.length; spot++) {
                if (placing.rooms[spot] == null) {
                    String refusal = refusal(room, spot);
                    if (refusal != null) {
                        why.merge(refusal, 1, Integer::sum);
                    }
                }
            }
            deadEnds.merge(
                    room
                            + " is needed "
                            + missing
                            + " more times and has "
                            + open
                            + " spots; most refused by "
                            + most(why),
                    1,
                    Integer::sum);
        }

        private static String most(Map<String, Integer> counted) {
            return counted.entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey)
                    .orElse("nothing");
        }

        private double pull(String room, int spot) {
            return 1
                    + placing.preferred(room, spot).stream()
                            .mapToDouble(Rule.Preference::weight)
                            .sum();
        }

        /** In a random order in which the heavier tend to come first. */
        private <T> List<T> shuffled(List<T> choices, ToDoubleFunction<T> weight) {
            record Drawn<T>(T choice, double key) {}
            return choices.stream()
                    .map(choice ->
                            new Drawn<>(
                                    choice,
                                    -StrictMath.log(1 - random.nextDouble())
                                            / weight.applyAsDouble(choice)))
                    .sorted(Comparator.comparingDouble(Drawn::key))
                    .map(Drawn::choice)
                    .toList();
        }

        /** The dead end that was met most often. */
        String reason() {
            return (tries > TRIES ? "gave up after " + TRIES + " tries; most often " : "")
                    + most(deadEnds);
        }
    }
}
