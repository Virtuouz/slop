package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Shape;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Draws the room map: the main route, side branches, loops, hidden doors and locks, in that order.
 * Then works out the facts about each spot.
 */
public final class MapStep implements Step {
    public static final String NAME = "map";

    /**
     * From this many spots on, a loop only joins spots that are few rooms apart. The rooms of a
     * loop have to come to lie beside each other, which two from far ends of a large place hardly
     * ever do.
     */
    private static final int MANY = 48;

    private static final int NEAR = 4;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Set<Key<?>> inputs() {
        return Set.of();
    }

    @Override
    public Set<Key<?>> outputs() {
        return Set.of(Key.ROOM_MAP, Key.SPOT_FACTS);
    }

    @Override
    public Optional<String> run(StepContext context) {
        Purpose purpose = context.recipe().purpose();
        Map<String, RoomType> rooms = context.recipe().rooms();
        Shape shape = MapSize.limited(context.recipe().shape(), rooms);
        List<MapSize> options = MapSize.options(purpose, rooms, shape);
        if (options.isEmpty()) {
            return Optional.of("the counts of the purpose don't fit its shape");
        }
        Random random = context.random();
        Drawing drawing = new Drawing(shape, random, options);
        if (!drawing.branches()) {
            return Optional.of("there is no place left for a side branch");
        }
        if (!drawing.loops(purpose.loops(), context.attempt())) {
            return Optional.of("there is no place for enough loops");
        }
        drawing.secrets(RoomCounts.total(RoomCounts.needed(purpose, rooms)));
        drawing.locks();
        RoomMap map = drawing.map();
        // Each part keeps the map walkable. This makes sure that they also do together.
        if (Walk.reach(map, true, null).cardinality() != map.spots().size()
                || !Walk.reach(map, false, null).get(map.goal())) {
            return Optional.of("not every spot can be reached");
        }
        context.put(Key.ROOM_MAP, map);
        context.put(Key.SPOT_FACTS, MapFacts.of(map));
        return Optional.empty();
    }

    /** One map while it is drawn. Spots 0 to {@code route - 1} are the main route, in order. */
    private static final class Drawing {
        private final Shape shape;
        private final Random random;
        private final int route;
        private final int branchCount;
        private final int extra;
        private final int spots;
        private final List<RoomMap.Connection> ways = new ArrayList<>();
        private final int[] doors;
        private final int[] depth;
        private final BitSet[] beside;
        private final BitSet hubs = new BitSet();
        private final BitSet hidden = new BitSet();
        private int placed;

        Drawing(Shape shape, Random random, List<MapSize> options) {
            this.shape = shape;
            this.random = random;
            // Each length is as likely as any other, however many branch counts it has.
            List<Integer> lengths = options.stream().map(MapSize::route).distinct().toList();
            int length = lengths.get(random.nextInt(lengths.size()));
            List<MapSize> ofLength =
                    options.stream().filter(option -> option.route() == length).toList();
            MapSize size = ofLength.get(random.nextInt(ofLength.size()));
            route = size.route();
            branchCount = size.branches();
            extra = between(size.extra());
            spots = route + extra;
            doors = new int[spots];
            depth = new int[spots];
            beside = new BitSet[spots];
            Arrays.setAll(beside, spot -> new BitSet(spots));
            placed = 1;
            for (int spot = 1; spot < route; spot++) {
                add(spot - 1);
            }
            chooseHubs();
        }

        private int between(IntRange range) {
            return range.min() + random.nextInt(range.max() - range.min() + 1);
        }

        private <T> T any(List<T> from) {
            return from.get(random.nextInt(from.size()));
        }

        /** A new spot behind this one. */
        private int add(int parent) {
            int spot = placed++;
            connect(parent, spot, RoomMap.Mark.OPEN);
            depth[spot] = depth[parent] + 1;
            return spot;
        }

        private void connect(int from, int to, RoomMap.Mark mark) {
            ways.add(new RoomMap.Connection(from, to, mark, Optional.empty()));
            doors[from]++;
            doors[to]++;
            beside[from].set(to);
            beside[to].set(from);
        }

        private boolean hasDoor(int spot) {
            return doors[spot] < (hubs.get(spot) ? shape.hubDoors() : shape.doors());
        }

        /** On the route and not the goal, inner spots before the entrance. */
        private void chooseHubs() {
            List<Integer> inner = new ArrayList<>(IntStream.range(1, route - 1).boxed().toList());
            Collections.shuffle(inner, random);
            inner.add(0);
            int count = between(shape.hubs());
            if (shape.branchFrom() == Shape.BranchFrom.HUBS && branchCount > 0) {
                int each = shape.hubDoors() - 2;
                count = Math.max(count, (branchCount + each - 1) / each);
            }
            inner.stream().limit(count).forEach(hubs::set);
        }

        boolean branches() {
            int[] lengths = new int[branchCount];
            Arrays.fill(lengths, shape.branchLength().min());
            for (int left = extra - branchCount * shape.branchLength().min(); left > 0; left--) {
                List<Integer> shorter =
                        IntStream.range(0, branchCount)
                                .filter(i -> lengths[i] < shape.branchLength().max())
                                .boxed()
                                .toList();
                lengths[any(shorter)]++;
            }
            // Where a branch may start. The goal stays the end of the way.
            List<Integer> starts =
                    new ArrayList<>(
                            IntStream.range(0, route - 1)
                                    .filter(spot ->
                                            shape.branchFrom() != Shape.BranchFrom.HUBS
                                                    || hubs.get(spot))
                                    .boxed()
                                    .toList());
            for (int length : lengths) {
                List<Integer> free =
                        starts.stream()
                                .filter(this::hasDoor)
                                .filter(spot -> depth[spot] + length <= shape.maxDepth())
                                .toList();
                if (free.isEmpty()) {
                    return false;
                }
                int spot = any(free);
                for (int i = 0; i < length; i++) {
                    spot = add(spot);
                    if (shape.branchFrom() == Shape.BranchFrom.ANYWHERE && i < length - 1) {
                        starts.add(spot);
                    }
                }
            }
            return true;
        }

        private record Loop(int from, int to) {}

        boolean loops(IntRange range, int attempt) {
            Shape.LoopKinds weights = shape.loopKinds();
            int wanted = between(range);
            if (spots >= MANY) {
                // Fewer with every try, as they are what such a place most often fails for.
                wanted = range.min() + (wanted - range.min()) / (1 + attempt);
            }
            List<RoomMap.Mark> kinds = new ArrayList<>();
            int made = 0;
            while (made < wanted) {
                List<List<Loop>> open = new ArrayList<>();
                int[] weight = {weights.open(), weights.shortcut(), weights.secret()};
                RoomMap.Mark[] marks = {
                    RoomMap.Mark.OPEN, RoomMap.Mark.SHORTCUT, RoomMap.Mark.SECRET
                };
                int total = 0;
                for (int kind = 0; kind < marks.length; kind++) {
                    open.add(weight[kind] > 0 ? possible(marks[kind]) : List.of());
                    if (open.get(kind).isEmpty()) {
                        weight[kind] = 0;
                    }
                    total += weight[kind];
                }
                if (total == 0) {
                    break;
                }
                int chosen = 0;
                for (int left = random.nextInt(total); left >= weight[chosen]; chosen++) {
                    left -= weight[chosen];
                }
                Loop loop = any(open.get(chosen));
                connect(loop.from(), loop.to(), marks[chosen]);
                made++;
            }
            return made >= range.min();
        }

        /** Every pair that a loop of this kind could connect. */
        private List<Loop> possible(RoomMap.Mark mark) {
            List<RoomMap.Connection> walked =
                    ways.stream().filter(way -> way.mark() == RoomMap.Mark.OPEN).toList();
            int[] fromEntrance = MapFacts.distances(spots, walked, 0, -1);
            int[] fromGoal = MapFacts.distances(spots, walked, route - 1, -1);
            List<Loop> loops = new ArrayList<>();
            for (int a = 0; a < spots; a++) {
                int[] fromHere =
                        spots >= MANY ? MapFacts.distances(spots, walked, a, -1) : new int[spots];
                for (int b = a + 1; b < spots; b++) {
                    if (!hasDoor(a) || !hasDoor(b) || connected(a, b) || fromHere[b] > NEAR) {
                        continue;
                    }
                    switch (mark) {
                        // An open way must not make the main route a detour.
                        case OPEN -> {
                            if (fromEntrance[a] + 1 + fromGoal[b] >= route - 1
                                    && fromEntrance[b] + 1 + fromGoal[a] >= route - 1) {
                                loops.add(new Loop(a, b));
                            }
                        }
                        // Worth opening only if it leads well back, and one at a spot is enough.
                        case SHORTCUT -> {
                            if (Math.abs(fromEntrance[a] - fromEntrance[b]) >= 2
                                    && !hasShortcut(a)
                                    && !hasShortcut(b)) {
                                boolean deeper = fromEntrance[a] > fromEntrance[b];
                                loops.add(deeper ? new Loop(a, b) : new Loop(b, a));
                            }
                        }
                        default -> loops.add(new Loop(a, b));
                    }
                }
            }
            return loops;
        }

        private boolean hasShortcut(int spot) {
            return ways.stream()
                    .anyMatch(way ->
                            way.mark() == RoomMap.Mark.SHORTCUT
                                    && (way.from() == spot || way.to() == spot));
        }

        private boolean connected(int a, int b) {
            return beside[a].get(b);
        }

        /** The spots cut off from the entrance if this connection were gone. */
        private BitSet behind(RoomMap.Connection gone) {
            int[] left =
                    MapFacts.distances(
                            spots, ways.stream().filter(way -> way != gone).toList(), 0, -1);
            BitSet cut = new BitSet();
            IntStream.range(0, spots).filter(spot -> left[spot] < 0).forEach(cut::set);
            return cut;
        }

        /** The first doors of side branches. The first {@code route - 1} ways are the route's. */
        private List<Integer> branchDoors() {
            return new ArrayList<>(IntStream.range(route - 1, spots - 1).boxed().toList());
        }

        /** Hides side branches, but never so many that the required rooms don't fit outside. */
        void secrets(int required) {
            int wanted = between(shape.secrets());
            List<Integer> doorsOfBranches = branchDoors();
            Collections.shuffle(doorsOfBranches, random);
            for (int index : doorsOfBranches) {
                if (wanted == 0) {
                    return;
                }
                RoomMap.Connection way = ways.get(index);
                BitSet cut = behind(way);
                BitSet after = (BitSet) hidden.clone();
                after.or(cut);
                if (!cut.isEmpty() && spots - after.cardinality() >= required) {
                    ways.set(index, mark(way, RoomMap.Mark.SECRET, Optional.empty()));
                    hidden.or(cut);
                    wanted--;
                }
            }
        }

        /** Locks doors that there is no way around, each with its key somewhere before it. */
        void locks() {
            int wanted = between(shape.locks());
            List<Integer> candidates =
                    new ArrayList<>(IntStream.range(0, spots - 1).boxed().toList());
            Collections.shuffle(candidates, random);
            for (int index : candidates) {
                if (wanted == 0) {
                    return;
                }
                RoomMap.Connection way = ways.get(index);
                // Not a hidden door, and not behind one.
                if (way.mark() != RoomMap.Mark.OPEN || hidden.get(way.to())) {
                    continue;
                }
                // What can be walked to with this door shut. A shortcut may lead around it.
                BitSet before = Walk.reach(map(), false, way);
                if (before.get(way.to())) {
                    continue;
                }
                List<Integer> keys =
                        before.stream()
                                .filter(spot -> spot != 0 && !hidden.get(spot))
                                .boxed()
                                .toList();
                if (keys.isEmpty()) {
                    continue;
                }
                // A key is a good reason to go down a side branch, or at least away from its door.
                List<Integer> ends =
                        keys.stream().filter(spot -> spot >= route && doors[spot] == 1).toList();
                List<Integer> away = keys.stream().filter(spot -> spot != way.from()).toList();
                int key = any(ends.isEmpty() ? away.isEmpty() ? keys : away : ends);
                ways.set(index, mark(way, RoomMap.Mark.LOCKED, Optional.of(key)));
                wanted--;
            }
        }

        private static RoomMap.Connection mark(
                RoomMap.Connection way, RoomMap.Mark mark, Optional<Integer> key) {
            return new RoomMap.Connection(way.from(), way.to(), mark, key);
        }

        RoomMap map() {
            return new RoomMap(
                    IntStream.range(0, spots)
                            .mapToObj(spot -> new RoomMap.Spot(spot, Optional.empty()))
                            .toList(),
                    ways,
                    IntStream.range(0, route).boxed().toList());
        }
    }
}
