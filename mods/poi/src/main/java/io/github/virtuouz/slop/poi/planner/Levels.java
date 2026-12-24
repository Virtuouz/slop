package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Floors;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Puts every spot of the map on a storey. The main route climbs towards the goal, or descends if the
 * place only goes down. In a place that goes both ways, side branches lead into the cellar. Other
 * branches stay on the storey they start from, unless it is full.
 *
 * @param of the storey of each spot; 0 is the entrance's
 * @param lowest the lowest storey in use
 * @param highest the highest
 */
record Levels(int[] of, int lowest, int highest) {
    /** How often a branch leaves its storey without having to. */
    private static final double MOVES = 0.3;

    /**
     * @param area the fewest modules of floor each spot needs
     * @param capacity the modules of one storey that rooms can be expected to fill
     * @param most the most storeys the height allows
     * @return the storeys, or why they can't be had
     */
    static Result of(
            RoomMap map, Floors floors, int[] area, int capacity, int most, Random random) {
        Tree tree = Tree.of(map);
        int total = Arrays.stream(area).sum();
        int needed = Math.max(1, (total + capacity - 1) / capacity);
        int upMax = Math.min(floors.up().max(), most - 1 - floors.down().min());
        int downMax = Math.min(floors.down().max(), most - 1 - floors.up().min());
        if (upMax < floors.up().min() || downMax < floors.down().min()) {
            return fail("there is not enough height for the floors the place needs");
        }
        int up = between(random, floors.up().min(), upMax);
        int down = between(random, floors.down().min(), downMax);
        up = Math.min(up, most - 1 - down);
        // A small footprint needs more storeys than were drawn.
        while (up + down + 1 < needed && (up < upMax || down < downMax) && up + down + 1 < most) {
            if (up < upMax && (down >= downMax || up >= down)) {
                up++;
            } else {
                down++;
            }
        }
        if (up + down + 1 < needed) {
            return fail(
                    "the rooms need " + needed + " floors and there may be " + (up + down + 1));
        }

        int[] level = new int[map.spots().size()];
        boolean cellar = upMax > 0 && down > 0;
        boolean sink = !cellar && down > 0;
        route(map, level, sink ? -down : up, random);
        for (int spot : tree.order()) {
            if (!map.route().contains(spot)) {
                level[spot] = level[tree.parent()[spot]];
            }
        }
        if (cellar) {
            dig(map, tree, level, down);
        }
        // Branches that lead on where the route couldn't, and a few that just go somewhere else.
        boolean[] kept = new boolean[level.length];
        for (int spot = 0; spot < level.length; spot++) {
            kept[spot] = level[spot] < 0 && cellar;
        }
        int[] used = new int[up + down + 1];
        for (int spot = 0; spot < level.length; spot++) {
            used[level[spot] + down] += area[spot];
        }
        List<Integer> branches = new ArrayList<>(tree.branches(map));
        java.util.Collections.shuffle(branches, random);
        for (int branch : branches) {
            if (kept[branch]) {
                continue;
            }
            List<Integer> spots = tree.under(branch);
            int here = level[branch];
            int size = spots.stream().mapToInt(spot -> area[spot]).sum();
            int best = here;
            boolean full = used[here + down] > capacity;
            boolean wants = reaches(level) < up || random.nextDouble() < MOVES;
            if (!full && !wants) {
                continue;
            }
            for (int other : new int[] {here + 1, here - 1}) {
                if (other >= (sink || cellar ? -down : 0)
                        && other <= (sink ? 0 : up)
                        && used[other + down] + size <= capacity
                        && (best == here || used[other + down] < used[best + down])) {
                    best = other;
                }
            }
            if (best != here) {
                used[here + down] -= size;
                used[best + down] += size;
                for (int spot : spots) {
                    level[spot] = best;
                }
            }
        }
        for (int storey = -down; storey <= up; storey++) {
            if (used[storey + down] > capacity) {
                return fail("floor " + storey + " has no room for all of its spots");
            }
        }
        int lowest = Arrays.stream(level).min().orElse(0);
        int highest = Arrays.stream(level).max().orElse(0);
        if (highest < floors.up().min() || -lowest < floors.down().min()) {
            return fail(
                    cellar && -lowest < floors.down().min()
                            ? "no side branch of the map can lead far enough down"
                            : "the map is too short for the floors the place needs");
        }
        return new Result(new Levels(level, lowest, highest), "");
    }

    record Result(Levels levels, String failure) {}

    private static Result fail(String why) {
        return new Result(null, why);
    }

    private static int reaches(int[] level) {
        return Arrays.stream(level).max().orElse(0);
    }

    private static int between(Random random, int min, int max) {
        return min + random.nextInt(max - min + 1);
    }

    /** Spreads the flights evenly along the main route. */
    private static void route(RoomMap map, int[] level, int to, Random random) {
        List<Integer> route = map.route();
        int flights = Math.min(Math.abs(to), route.size() - 1);
        double phase = random.nextDouble() * 0.999;
        for (int i = 0; i < route.size(); i++) {
            int climbed = (int) (i * flights / (double) Math.max(1, route.size() - 1) + phase);
            level[route.get(i)] = Integer.signum(to) * Math.min(flights, climbed);
        }
    }

    /** Sends the branches that start lowest down into the cellar, one storey for each room. */
    private static void dig(RoomMap map, Tree tree, int[] level, int down) {
        List<Integer> branches = new ArrayList<>(tree.branches(map));
        branches.sort(
                java.util.Comparator.<Integer>comparingInt(spot -> level[tree.parent()[spot]])
                        .thenComparingInt(spot -> -tree.height(spot)));
        int reached = 0;
        for (int branch : branches) {
            if (reached >= down) {
                return;
            }
            for (int spot : tree.under(branch)) {
                int steps = tree.depth()[spot] - tree.depth()[branch] + 1;
                level[spot] = -Math.min(down, steps);
                reached = Math.max(reached, -level[spot]);
            }
        }
    }

    /**
     * Which spot each is first reached from, along the main route before anything else and never
     * through a shortcut.
     *
     * @param order every spot after its parent
     */
    private record Tree(int[] parent, int[] depth, List<Integer> order) {
        static Tree of(RoomMap map) {
            int spots = map.spots().size();
            int[] parent = new int[spots];
            int[] depth = new int[spots];
            Arrays.fill(parent, -1);
            List<Integer> order = new ArrayList<>(map.route());
            for (int i = 1; i < order.size(); i++) {
                parent[order.get(i)] = order.get(i - 1);
                depth[order.get(i)] = i;
            }
            for (int i = 0; order.size() < spots; i++) {
                int spot = order.get(i);
                for (RoomMap.Connection way : map.connections()) {
                    int other =
                            way.from() == spot ? way.to() : way.to() == spot ? way.from() : -1;
                    if (other >= 0
                            && way.mark() != RoomMap.Mark.SHORTCUT
                            && !order.contains(other)) {
                        parent[other] = spot;
                        depth[other] = depth[spot] + 1;
                        order.add(other);
                    }
                }
            }
            return new Tree(parent, depth, order);
        }

        /** The first spot of every side branch off the main route. */
        List<Integer> branches(RoomMap map) {
            return order.stream()
                    .filter(spot ->
                            !map.route().contains(spot) && map.route().contains(parent[spot]))
                    .toList();
        }

        /** A spot and all that are reached through it. */
        List<Integer> under(int top) {
            List<Integer> under = new ArrayList<>(List.of(top));
            for (int spot : order) {
                if (under.contains(parent[spot])) {
                    under.add(spot);
                }
            }
            return under;
        }

        int height(int top) {
            return under(top).stream().mapToInt(spot -> depth[spot]).max().orElse(0) - depth[top];
        }
    }
}
