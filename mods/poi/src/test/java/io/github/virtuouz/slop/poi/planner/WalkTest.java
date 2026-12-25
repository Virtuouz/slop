package io.github.virtuouz.slop.poi.planner;

import static io.github.virtuouz.slop.poi.planner.LayoutTest.range;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap.Mark;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import io.github.virtuouz.slop.poi.planner.plan.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class WalkTest {
    private static final int PLANS = Integer.getInteger("slop.poi.walk.plans", 300);

    /**
     * A plan made by hand. It starts as two rooms of 5 by 5 side by side, west and east, with a
     * door between them and the way in on the west.
     */
    private static final class Hand {
        final List<RoomMap.Connection> connections = new ArrayList<>();
        final List<Room> rooms = new ArrayList<>();
        final List<Door> doors = new ArrayList<>();
        final List<Stairs> stairs = new ArrayList<>();
        final List<Opening> openings = new ArrayList<>();
        final List<Marker> markers = new ArrayList<>();
        int goal = 1;

        static Hand house() {
            Hand hand = new Hand();
            hand.room(1, 1, 1);
            hand.room(7, 1, 1);
            hand.door(0, 1, Mark.OPEN, box(6, 1, 3, 1, 2, 1), Facing.EAST);
            hand.entrance();
            return hand;
        }

        /** A room of 7 by 5 with another one over it, and no way up yet. */
        static Hand tower() {
            Hand hand = new Hand();
            hand.rooms.add(new Room(0, box(1, 1, 1, 7, 3, 5), 0, List.of()));
            hand.rooms.add(new Room(1, box(1, 5, 1, 7, 3, 5), 1, List.of()));
            hand.entrance();
            return hand;
        }

        void entrance() {
            openings.add(new Opening("doorway", box(0, 1, 2, 1, 2, 1), Facing.WEST));
        }

        void room(int x, int y, int z) {
            rooms.add(new Room(rooms.size(), box(x, y, z, 5, 3, 5), 0, List.of()));
        }

        void door(int from, int to, Mark mark, Box box, Facing facing) {
            doors.add(new Door(from, to, mark, box, List.of(), facing));
            connect(from, to, mark, Optional.empty());
        }

        void connect(int from, int to, Mark mark, Optional<Integer> key) {
            connections.add(new RoomMap.Connection(from, to, mark, key));
        }

        /** The door between the first two rooms with another mark. */
        Hand marked(Mark mark, Integer key) {
            Door old =
                    doors.set(0, new Door(0, 1, mark, doors.get(0).box(), List.of(), Facing.EAST));
            assertEquals(0, old.from());
            connections.set(0, new RoomMap.Connection(0, 1, mark, Optional.ofNullable(key)));
            return this;
        }

        Hand stairs(String kind, Box box, Facing facing, Mark mark) {
            stairs.add(new Stairs(0, 1, mark, kind, box, facing));
            connect(0, 1, mark, Optional.empty());
            return this;
        }

        Hand furniture(String id, int x, int y, int z) {
            markers.add(marker(Marker.Kind.FURNITURE, id, new Pos(x, y, z), Facing.SOUTH));
            return this;
        }

        Hand chest(int x, int y, int z, Facing facing) {
            markers.add(marker(Marker.Kind.LOOT, "loot", new Pos(x, y, z), facing));
            return this;
        }

        Plan plan() {
            List<RoomMap.Spot> spots =
                    IntStream.range(0, rooms.size())
                            .mapToObj(i -> new RoomMap.Spot(i, Optional.of("test:room")))
                            .toList();
            RoomMap map = new RoomMap(spots, connections, List.of(0, goal));
            return new Plan(
                    "test:place",
                    new Theme("test:style", "test:history"),
                    0,
                    map,
                    List.of(),
                    rooms,
                    doors,
                    stairs,
                    openings,
                    markers);
        }

        void sound() {
            assertEquals(List.of(), Walkthrough.walk(plan()).problems());
        }

        void found(String what) {
            List<Walkthrough.Problem> problems = Walkthrough.walk(plan()).problems();
            assertTrue(
                    problems.stream().anyMatch(problem -> problem.what().contains(what)),
                    "no \"" + what + "\" in " + problems);
        }
    }

    private static Box box(int x, int y, int z, int width, int height, int length) {
        return new Box(new Pos(x, y, z), width, height, length);
    }

    private static Marker marker(Marker.Kind kind, String id, Pos pos, Facing facing) {
        return new Marker(kind, id, pos, facing, 0);
    }

    private static final String GOAL = "the goal, spot 1 (test:room) can't be reached";

    @Test
    void aSoundHouseIsSound() {
        Hand.house().sound();
        Hand.house().furniture("test:table", 3, 1, 1).chest(10, 1, 5, Facing.NORTH).sound();
    }

    @Test
    void shutWaysAreFound() {
        Hand none = Hand.house();
        none.doors.clear();
        none.found(GOAL);

        Hand low = Hand.house();
        low.doors.set(0, new Door(0, 1, Mark.OPEN, box(6, 1, 3, 1, 1, 1), List.of(), Facing.EAST));
        low.found(GOAL);

        Hand outside = Hand.house();
        outside.openings.clear();
        outside.found("there is no way in");

        Hand window = Hand.house();
        window.openings.add(new Opening("window", box(6, 1, 3, 1, 2, 1), Facing.EAST));
        window.sound();
        window.doors.clear();
        window.found(GOAL);
    }

    @Test
    void furnitureInFrontOfDoorsAndChestsIsFound() {
        Hand.house().furniture("test:table", 5, 1, 3).found("furniture before the door");
        Hand.house().furniture("test:table", 7, 2, 3).found("furniture before the door");
        Hand.house().furniture("test:table", 1, 1, 2).found("furniture before the way in");
        Hand.house()
                .chest(10, 1, 5, Facing.NORTH)
                .furniture("test:table", 10, 1, 4)
                .found("furniture before a chest");
        Hand.house()
                .chest(10, 1, 5, Facing.NORTH)
                .furniture("test:table", 10, 2, 5)
                .found("furniture on a chest");
    }

    @Test
    void fencesShutButLowPiecesAreJumped() {
        Hand fence = Hand.house();
        Hand table = Hand.house();
        for (int z = 1; z <= 5; z++) {
            fence.furniture("slop_poi:fence", 3, 1, z);
            table.furniture("test:table", 3, 1, z);
        }
        fence.found(GOAL);
        table.sound();
    }

    @Test
    void aChestBehindAFenceIsFound() {
        Hand.house()
                .chest(11, 1, 5, Facing.NORTH)
                .furniture("slop_poi:fence", 10, 1, 5)
                .furniture("slop_poi:fence", 11, 1, 4)
                .found("a chest can't be reached");
    }

    @Test
    void aMobInFurnitureIsFound() {
        Hand hand = Hand.house().furniture("test:table", 9, 1, 2);
        hand.markers.add(marker(Marker.Kind.MOB, "test:mob", new Pos(9, 1, 2), Facing.SOUTH));
        hand.found("no room for test:mob");
    }

    @Test
    void locksNeedTheirKeyFirst() {
        // The key lies before the lock.
        Hand.house().marked(Mark.LOCKED, 0).sound();
        // Behind it.
        Hand.house().marked(Mark.LOCKED, 1).found(GOAL);
        Hand.house().marked(Mark.LOCKED, null).found("has no key");

        // In a third room to the south.
        Hand side = Hand.house();
        side.room(1, 1, 7);
        side.door(0, 2, Mark.OPEN, box(3, 1, 6, 1, 2, 1), Facing.SOUTH);
        side.marked(Mark.LOCKED, 2).sound();
    }

    @Test
    void shortcutsOpenFromTheirOwnSide() {
        Hand.house().marked(Mark.SHORTCUT, null).sound();

        Hand wrong = Hand.house();
        wrong.doors.set(
                0, new Door(1, 0, Mark.SHORTCUT, box(6, 1, 3, 1, 2, 1), List.of(), Facing.WEST));
        wrong.connections.set(0, new RoomMap.Connection(1, 0, Mark.SHORTCUT, Optional.empty()));
        wrong.found(GOAL);
    }

    @Test
    void aHiddenWayIsNotTheOnlyOne() {
        Hand.house().marked(Mark.SECRET, null).found("the only way to the goal");

        // A hidden room that is no goal is fine.
        Hand aside = Hand.house();
        aside.room(1, 1, 7);
        aside.door(0, 2, Mark.SECRET, box(3, 1, 6, 1, 2, 1), Facing.SOUTH);
        aside.sound();
    }

    @Test
    void everyKindOfStairsIsWalked() {
        Hand.tower().stairs(Stairs.STRAIGHT, box(2, 1, 3, 4, 7, 1), Facing.WEST, Mark.OPEN).sound();
        Hand.tower().stairs(Stairs.SPIRAL, box(3, 1, 2, 3, 7, 3), Facing.WEST, Mark.OPEN).sound();
        Hand.tower().stairs(Stairs.LADDER, box(4, 1, 3, 1, 6, 1), Facing.WEST, Mark.OPEN).sound();
    }

    @Test
    void brokenStairsAreFound() {
        Hand.tower().found(GOAL);
        // Too short: one block of the straight flight could still be jumped, two can't.
        Hand.tower()
                .stairs(Stairs.STRAIGHT, box(2, 1, 3, 2, 5, 1), Facing.WEST, Mark.OPEN)
                .found(GOAL);
        Hand.tower()
                .stairs(Stairs.LADDER, box(4, 1, 3, 1, 5, 1), Facing.WEST, Mark.OPEN)
                .found(GOAL);
        // A piece on a step, before the first step, and on a ladder.
        Hand.tower()
                .stairs(Stairs.STRAIGHT, box(2, 1, 3, 4, 7, 1), Facing.WEST, Mark.OPEN)
                .furniture("test:table", 3, 3, 3)
                .found("furniture in the stairs");
        Hand.tower()
                .stairs(Stairs.STRAIGHT, box(2, 1, 3, 4, 7, 1), Facing.WEST, Mark.OPEN)
                .furniture("test:table", 1, 1, 3)
                .found("furniture before the stairs");
        Hand.tower()
                .stairs(Stairs.LADDER, box(4, 1, 3, 1, 6, 1), Facing.WEST, Mark.OPEN)
                .furniture("test:table", 3, 1, 3)
                .found("furniture before the stairs");
        Hand.tower()
                .stairs(Stairs.STRAIGHT, box(2, 1, 3, 4, 7, 1), Facing.WEST, Mark.LOCKED)
                .found(GOAL);
    }

    @Test
    void aPitThatCantBeLeftIsFound() {
        Hand pit = Hand.house();
        pit.openings.add(new Opening("breach", box(3, -4, 3, 1, 5, 1), Facing.NORTH));
        pit.found("can get in and not out");

        // One block deep is jumped out of.
        Hand dent = Hand.house();
        dent.openings.add(new Opening("breach", box(3, 0, 3, 1, 1, 1), Facing.NORTH));
        dent.sound();
    }

    @Test
    void aPitThatOnlyAHiddenWayLeadsOutOfIsFound() {
        // A hidden cellar under the first room, with a hidden ladder.
        Hand cellar = Hand.house();
        cellar.rooms.add(new Room(2, box(1, -4, 1, 5, 3, 5), -1, List.of()));
        cellar.stairs.add(
                new Stairs(0, 2, Mark.SECRET, Stairs.LADDER, box(4, -4, 3, 1, 7, 1), Facing.WEST));
        cellar.connect(0, 2, Mark.SECRET, Optional.empty());
        cellar.sound();

        // A hole that drops whoever didn't find the ladder into it.
        cellar.openings.add(new Opening("breach", box(2, -1, 2, 1, 2, 1), Facing.NORTH));
        cellar.found("can get in and not out");
        assertEquals(1, Walkthrough.walk(cellar.plan()).problems().size());
    }

    @Test
    void aFallThatHurtsIsNoWay() {
        Hand drop = new Hand();
        drop.rooms.add(new Room(0, box(1, 6, 1, 5, 3, 5), 0, List.of()));
        drop.rooms.add(new Room(1, box(7, 1, 1, 5, 3, 5), -1, List.of()));
        drop.openings.add(new Opening("doorway", box(0, 6, 2, 1, 2, 1), Facing.WEST));
        drop.openings.add(new Opening("breach", box(6, 1, 3, 1, 7, 1), Facing.EAST));
        drop.found(GOAL);
    }

    @Test
    void aFailedWalkDrawsTheLayoutAgainAndThenTheMap() {
        List<String> drawn = new ArrayList<>();
        Step shut =
                new Step() {
                    @Override
                    public String name() {
                        return "walk";
                    }

                    @Override
                    public Set<Key<?>> inputs() {
                        return Set.of(Key.ROOM_MAP, Key.ROOMS);
                    }

                    @Override
                    public Set<Key<?>> outputs() {
                        return Set.of();
                    }

                    @Override
                    public Optional<String> redoFrom() {
                        return Optional.of("layout");
                    }

                    @Override
                    public Optional<String> run(StepContext context) {
                        drawn.add(context.get(Key.ROOM_MAP) + "\n" + context.get(Key.ROOMS));
                        return Optional.of("shut");
                    }
                };
        LayoutTest.Place place =
                LayoutTest.place("palace", "slop_poi:surface", 48, 24, range(0, 0), range(0, 0));
        Planner planner = Planner.standard().replace("walk", shut);
        // A seed with which no layout fails on its own.
        for (long seed = 0; seed < 1000 && drawn.size() != Planner.ATTEMPTS; seed++) {
            drawn.clear();
            planner.plan(place.recipe(), place.site(seed), seed);
        }
        assertEquals(Planner.ATTEMPTS, drawn.size());
        for (int i = 0; i < drawn.size(); i += 2) {
            String[] first = drawn.get(i).split("\n");
            String[] second = drawn.get(i + 1).split("\n");
            assertEquals(first[0], second[0], "the same map");
            assertNotEquals(first[1], second[1], "another layout");
            if (i > 0) {
                assertNotEquals(first[0], drawn.get(i - 1).split("\n")[0], "another map");
            }
        }
    }

    /** Puts furniture and chests anywhere in the rooms, as careless as can be. */
    private static final class Clutter implements Step {
        @Override
        public String name() {
            return "clutter";
        }

        @Override
        public Set<Key<?>> inputs() {
            return Set.of(Key.ROOMS);
        }

        @Override
        public Set<Key<?>> outputs() {
            return Set.of(Key.MARKERS);
        }

        @Override
        public Optional<String> run(StepContext context) {
            Random random = context.random();
            List<Marker> markers = new ArrayList<>();
            for (Room room : context.get(Key.ROOMS)) {
                Box box = room.box();
                for (int i = box.width() * box.length() / 12; i > 0; i--) {
                    Pos pos =
                            new Pos(
                                    box.from().x() + random.nextInt(box.width()),
                                    box.from().y(),
                                    box.from().z() + random.nextInt(box.length()));
                    if (markers.stream().noneMatch(marker -> marker.pos().equals(pos))) {
                        markers.add(
                                new Marker(
                                        i == 1 ? Marker.Kind.LOOT : Marker.Kind.FURNITURE,
                                        "test:piece",
                                        pos,
                                        Facing.values()[random.nextInt(4)],
                                        room.spot()));
                    }
                }
            }
            context.put(Key.MARKERS, List.copyOf(markers));
            return Optional.empty();
        }
    }

    @Test
    void furnitureInTheWayIsTakenOut() {
        LayoutTest.Place place =
                LayoutTest.place("keep", "slop_poi:surface", 33, 40, range(1, 3), range(1, 2));
        Planner planner = Planner.standard().after("layout", new Clutter());
        int made = 0;
        for (long seed = 0; seed < 100; seed++) {
            var plan = planner.plan(place.recipe(), place.site(seed), seed).plan();
            if (plan.isPresent()) {
                made++;
                assertEquals(List.of(), Walkthrough.walk(plan.get()).problems(), "seed " + seed);
            }
        }
        // Some chests end up where no few pieces free them, but most plans are saved.
        assertTrue(made > 50, "only " + made + " of 100");
    }

    @Test
    void upwardsIsAlwaysWalked() {
        walk("up", LayoutTest.place("keep", "slop_poi:surface", 23, 48, range(2, 6), range(0, 0)));
    }

    @Test
    void downwardsIsAlwaysWalked() {
        walk(
                "down",
                LayoutTest.place(
                        "crypt", "slop_poi:underground", 48, 32, range(0, 0), range(1, 3)));
    }

    @Test
    void flatIsAlwaysWalked() {
        walk(
                "flat",
                LayoutTest.place("palace", "slop_poi:surface", 48, 24, range(0, 0), range(0, 0)));
    }

    @Test
    void aTowerWithACellarIsAlwaysWalked() {
        walk(
                "mixed",
                LayoutTest.place("keep", "slop_poi:surface", 33, 40, range(1, 3), range(1, 2)));
    }

    /** Counts the attempts, each of which lays out once. */
    private static final class Attempts implements Step {
        private final LayoutStep step = new LayoutStep();
        final ThreadLocal<int[]> count = ThreadLocal.withInitial(() -> new int[1]);

        @Override
        public String name() {
            return step.name();
        }

        @Override
        public Set<Key<?>> inputs() {
            return step.inputs();
        }

        @Override
        public Set<Key<?>> outputs() {
            return step.outputs();
        }

        @Override
        public Optional<String> run(StepContext context) {
            count.get()[0]++;
            return step.run(context);
        }
    }

    /** The walk step, timed. */
    private static final class Timed implements Step {
        private final WalkStep step = new WalkStep();
        final AtomicLong nanos = new AtomicLong();

        @Override
        public String name() {
            return step.name();
        }

        @Override
        public Set<Key<?>> inputs() {
            return step.inputs();
        }

        @Override
        public Set<Key<?>> outputs() {
            return step.outputs();
        }

        @Override
        public Optional<String> redoFrom() {
            return step.redoFrom();
        }

        @Override
        public Optional<String> run(StepContext context) {
            long start = System.nanoTime();
            Optional<String> failure = step.run(context);
            nanos.addAndGet(System.nanoTime() - start);
            return failure;
        }
    }

    private static void walk(String name, LayoutTest.Place place) {
        Attempts attempts = new Attempts();
        Timed walking = new Timed();
        Planner planner = Planner.standard().replace("layout", attempts).replace("walk", walking);
        AtomicInteger[] needed = new AtomicInteger[Planner.ATTEMPTS + 1];
        for (int i = 0; i < needed.length; i++) {
            needed[i] = new AtomicInteger();
        }
        AtomicLongArray nanos = new AtomicLongArray(PLANS);
        LongStream.range(0, PLANS)
                .parallel()
                .forEach(seed -> {
                    attempts.count.get()[0] = 0;
                    long start = System.nanoTime();
                    Planner.Result result = planner.plan(place.recipe(), place.site(seed), seed);
                    nanos.set((int) seed, System.nanoTime() - start);
                    assertTrue(
                            result.plan().isPresent(),
                            name + " seed " + seed + ": " + result.reason());
                    needed[attempts.count.get()[0]].incrementAndGet();
                });
        long[] sorted = IntStream.range(0, PLANS).mapToLong(nanos::get).sorted().toArray();
        double walked = 100.0 * walking.nanos.get() / LongStream.of(sorted).sum();
        // The slowest again, alone and three times each, to see what is the plan's own time.
        long alone = 0;
        for (int seed :
                IntStream.range(0, PLANS)
                        .boxed()
                        .sorted((a, b) -> Long.compare(nanos.get(b), nanos.get(a)))
                        .limit(20)
                        .toList()) {
            long best = Long.MAX_VALUE;
            for (int again = 0; again < 3; again++) {
                long start = System.nanoTime();
                planner.plan(place.recipe(), place.site(seed), seed);
                best = Math.min(best, System.nanoTime() - start);
            }
            alone = Math.max(alone, best);
        }
        StringBuilder counts = new StringBuilder();
        for (int i = 1; i < needed.length; i++) {
            counts.append(' ').append(needed[i].get());
        }
        // Only told, never asserted: how long it takes depends on the machine.
        System.out.printf(
                "walk %s: %d plans; plans needing 1, 2, 3 and so on attempts:%s; ms per plan: mean %.2f,"
                        + " median %.2f, 99th in 100 %.2f, slowest %.2f; the slowest planned again alone %.2f; walking is %.0f%% of"
                        + " the time%n",
                name,
                PLANS,
                counts,
                LongStream.of(sorted).average().orElse(0) / 1e6,
                sorted[PLANS / 2] / 1e6,
                sorted[PLANS * 99 / 100] / 1e6,
                sorted[PLANS - 1] / 1e6,
                alone / 1e6,
                walked);
    }
}
