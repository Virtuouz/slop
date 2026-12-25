package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Check;
import io.github.virtuouz.slop.poi.planner.data.Place;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Rule;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

/** A map with rooms on some or all of its spots, for asking the rules about. */
final class Placing {
    final Recipe recipe;
    final RoomMap map;
    final List<SpotFacts> facts;
    final Map<String, RoomRules> rules = new LinkedHashMap<>();
    final String[] rooms;

    /** Of each room's rules, those that are about other rooms. */
    private final Map<String, List<Map.Entry<String, Rule>>> aboutRooms = new LinkedHashMap<>();

    /**
     * Whether an empty spot could still get one of these rooms. The search narrows this down; by
     * itself anything may still happen.
     */
    BiPredicate<Integer, List<String>> mayStillGet = (spot, wanted) -> true;

    private final List<List<Integer>> ways = new ArrayList<>();
    private final int[][] steps;

    Placing(Recipe recipe, RoomMap map, List<SpotFacts> facts) {
        this.recipe = recipe;
        this.map = map;
        this.facts = facts;
        recipe.rooms()
                .forEach((id, room) ->
                        rules.put(id, RoomRules.of(id, room, recipe.purpose(), recipe.roomTags())));
        rules.forEach((id, ofRoom) ->
                aboutRooms.put(
                        id,
                        ofRoom.requires().entrySet().stream()
                                .filter(rule ->
                                        rule.getValue().check().looks() == Check.Looks.FOR_ROOMS
                                                || rule.getValue().check().looks()
                                                        == Check.Looks.AGAINST_ROOMS)
                                .toList()));
        int spots = map.spots().size();
        rooms = new String[spots];
        steps = new int[spots][];
        for (int spot = 0; spot < spots; spot++) {
            rooms[spot] = map.spots().get(spot).room().orElse(null);
            ways.add(new ArrayList<>());
        }
        for (RoomMap.Connection way : MapFacts.ways(map)) {
            ways.get(way.from()).add(way.to());
            ways.get(way.to()).add(way.from());
        }
    }

    /** Why the room can't be at this spot, whatever else is placed; null if it can. */
    String refusal(String room, int spot) {
        RoomType type = recipe.rooms().get(room);
        if (facts.get(spot).doors() > type.maxDoors()) {
            return "max_doors " + type.maxDoors();
        }
        for (Map.Entry<String, Rule> rule : rules.get(room).requires().entrySet()) {
            Check check = rule.getValue().check();
            if (check.looks() == Check.Looks.AT_THE_MAP && !check.holds(at(spot, false))) {
                return rule.getKey();
            }
        }
        return null;
    }

    /**
     * The first rule about other rooms that the room at this spot can't meet any more, whatever
     * goes on the empty spots; null if there is none.
     */
    String broken(int spot) {
        for (Map.Entry<String, Rule> rule : aboutRooms.get(rooms[spot])) {
            Check check = rule.getValue().check();
            // An empty spot may still become what a rule asks for, never what it forbids.
            if (!check.holds(at(spot, check.looks() == Check.Looks.FOR_ROOMS))) {
                return rule.getKey();
            }
        }
        return null;
    }

    /**
     * Why the room can't go on this empty spot with what stands now, as {@code room: rule} of
     * whichever room's rule it is; null if nothing speaks against it. Everything placed must hold
     * its rules already, so that only what this room can change is looked at.
     */
    String clash(String room, int spot) {
        rooms[spot] = room;
        String broken = broken(spot);
        String why = broken == null ? null : room + ": " + broken;
        for (int other = 0; other < rooms.length && why == null; other++) {
            if (other == spot || rooms[other] == null) {
                continue;
            }
            for (Map.Entry<String, Rule> rule : aboutRooms.get(rooms[other])) {
                Check check = rule.getValue().check();
                // An empty spot counted as whatever a rule asks for and as nothing it forbids.
                boolean named = RoomRules.matches(room, check.rooms(), recipe.roomTags());
                if (named == (check.looks() == Check.Looks.AGAINST_ROOMS)
                        && !check.holds(at(other, check.looks() == Check.Looks.FOR_ROOMS))) {
                    why = rooms[other] + ": " + rule.getKey();
                    break;
                }
            }
        }
        rooms[spot] = null;
        return why;
    }

    /** The preferences of a room that hold at a spot, with the rooms placed so far. */
    List<Rule.Preference> preferred(String room, int spot) {
        Place place = at(spot, false);
        return rules.get(room).prefers().stream()
                .filter(preference ->
                        preference.rules().stream().allMatch(rule -> rule.check().holds(place)))
                .toList();
    }

    /** The spot as the layout step sees it, with the space its room has or is about to get. */
    Place at(int spot, Place.Space space) {
        return at(spot, false, space);
    }

    private Place at(int spot, boolean emptyCounts) {
        return at(spot, emptyCounts, null);
    }

    private Place at(int spot, boolean emptyCounts, Place.Space space) {
        return new Place() {
            @Override
            public Space space() {
                return space;
            }

            @Override
            public SpotFacts spot() {
                return facts.get(spot);
            }

            @Override
            public List<SpotFacts> all() {
                return facts;
            }

            @Override
            public boolean goal() {
                return map.goal() == spot;
            }

            @Override
            public int stepsTo(int other) {
                return from(spot)[other];
            }

            @Override
            public boolean is(int other, List<String> wanted) {
                return rooms[other] == null
                        ? emptyCounts && mayStillGet.test(other, wanted)
                        : RoomRules.matches(rooms[other], wanted, recipe.roomTags());
            }

            @Override
            public boolean reachableWithout(List<String> avoided) {
                boolean[] reached = new boolean[rooms.length];
                Deque<Integer> next = new ArrayDeque<>(List.of(map.entrance()));
                reached[map.entrance()] = true;
                // The spot itself doesn't count as passed through.
                while (!next.isEmpty()) {
                    int here = next.remove();
                    if (here == spot) {
                        return true;
                    }
                    if (is(here, avoided)) {
                        continue;
                    }
                    for (int other : ways.get(here)) {
                        if (!reached[other]) {
                            reached[other] = true;
                            next.add(other);
                        }
                    }
                }
                return false;
            }
        };
    }

    private int[] from(int spot) {
        if (steps[spot] == null) {
            int[] found = new int[rooms.length];
            Arrays.fill(found, Integer.MAX_VALUE);
            found[spot] = 0;
            Deque<Integer> next = new ArrayDeque<>(List.of(spot));
            while (!next.isEmpty()) {
                int here = next.remove();
                for (int other : ways.get(here)) {
                    if (found[other] == Integer.MAX_VALUE) {
                        found[other] = found[here] + 1;
                        next.add(other);
                    }
                }
            }
            steps[spot] = found;
        }
        return steps[spot];
    }

    RoomMap filled() {
        List<RoomMap.Spot> spots = new ArrayList<>();
        for (int spot = 0; spot < rooms.length; spot++) {
            spots.add(new RoomMap.Spot(spot, java.util.Optional.ofNullable(rooms[spot])));
        }
        return new RoomMap(spots, map.connections(), map.route());
    }
}
