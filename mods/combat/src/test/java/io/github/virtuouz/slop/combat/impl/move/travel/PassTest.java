package io.github.virtuouz.slop.combat.impl.move.travel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.data.Loaded;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Room;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Track;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A step that goes past somebody, and the turn to them, without a world. */
class PassTest {
    private static final ResourceLocation ID = ResourceLocation.parse("test:pass");
    private static final String MOVE =
            """
            {"ways": [{"to": "cut"}], "nodes": {"cut": {"ticks": 20, "clip": "test:pass",
              "step": [[2, 0, 0, 0], [4, 0, 0, 1], [9, 0, 0, 3]],
              "pass": {"reach": 3.5, "behind": 1.1, "wide": 1.6}, "face": [3, 20, 20]}}}
            """;

    private static Graph graph(String json) {
        return Loaded.codec(Graph.CODEC)
                .parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                .getOrThrow()
                .value()
                .orElseThrow();
    }

    private static String refused(String json) {
        Loaded<Graph> loaded =
                Loaded.codec(Graph.CODEC)
                        .parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                        .getOrThrow();
        assertTrue(loaded.value().isEmpty(), "Accepted");
        return loaded.error();
    }

    private static Run run(boolean mirrored) {
        Track still =
                new Track(
                        List.of(
                                new Track.Key(0, 0, 1, 0.5F, 0, 0, 0, 1),
                                new Track.Key(20, 0, 1, 0.5F, 0, 0, 0, 1)));
        Plan plan =
                Plan.of(ID, graph(MOVE), id -> new BladePath(Map.of("main", still))).getOrThrow();
        Ask ask = new Ask(ID, 1, 1, 1, mirrored, Set.of(), Steering.NONE);
        return Run.begin(1, plan, ask, 0, leap -> true).orElseThrow();
    }

    private static AABB box(double x, double z, double wide) {
        return new AABB(x - wide / 2, 0, z - wide / 2, x + wide / 2, 1.8, z + wide / 2);
    }

    private static final AABB OWN = box(0, 0, 0.6);

    /** A flat floor wherever {@code ground} says, and room wherever {@code open} does. */
    private record Scene(List<Crowd.Body> bodies, Predicate<Vec3> ground, Predicate<Vec3> open)
            implements Crowd, Room {
        @Override
        public List<AABB> near(AABB area, boolean landing) {
            return bodies.stream().map(Crowd.Body::box).filter(area::intersects).toList();
        }

        @Override
        public List<Crowd.Body> bodies(AABB area) {
            return bodies.stream().filter(other -> area.intersects(other.box())).toList();
        }

        @Override
        public boolean fits(Vec3 feet) {
            return open.test(feet);
        }

        @Override
        public OptionalDouble ground(Vec3 feet, double deep) {
            AABB there = OWN.move(feet.x, 0, feet.z).inflate(0.05, 0, 0.05);
            boolean taken = bodies.stream().anyMatch(other -> there.intersects(other.box()));
            return !taken && ground.test(feet) && feet.y <= deep
                    ? OptionalDouble.of(0)
                    : OptionalDouble.empty();
        }
    }

    private static Scene scene(Crowd.Body... bodies) {
        return new Scene(List.of(bodies), at -> true, at -> true);
    }

    private static Crowd.Body foe(int id, double x, double z, double wide) {
        return new Crowd.Body(id, box(x, z, wide), true);
    }

    private static Run.Passed find(Scene scene, double yaw, boolean mirrored) {
        return Pass.find(run(mirrored), new Stand(Vec3.ZERO, yaw, 0), OWN, 0.6, scene, scene);
    }

    private static Run.Passed find(Scene scene) {
        return find(scene, 0, false);
    }

    /** How near the body's box comes to another on its way, at most: below 0 they overlap. */
    private static double nearest(Run.Passed passed, AABB other) {
        double nearest = 10;
        for (int i = 1; i < passed.way().size(); i++) {
            for (int part = 0; part <= 100; part++) {
                Vec3 at = passed.way().get(i - 1).lerp(passed.way().get(i), part / 100.0);
                AABB own = OWN.move(at);
                double x = Math.max(other.minX - own.maxX, own.minX - other.maxX);
                double z = Math.max(other.minZ - own.maxZ, own.minZ - other.maxZ);
                // Between the two boxes, also past a corner. Below 0 they overlap.
                nearest =
                        Math.min(
                                nearest,
                                x <= 0 && z <= 0
                                        ? Math.max(x, z)
                                        : Math.hypot(Math.max(0, x), Math.max(0, z)));
            }
        }
        return nearest;
    }

    @Test
    void withNobodyAheadTheStepIsTheNodesOwn() {
        assertSame(Run.Passed.NONE, find(scene()));
        // Behind, beside and too far ahead is nobody either.
        assertSame(Run.Passed.NONE, find(scene(foe(7, 0, -2, 0.6))));
        assertSame(Run.Passed.NONE, find(scene(foe(7, 1.5, 2, 0.6))));
        assertSame(Run.Passed.NONE, find(scene(foe(7, 0, 4.5, 0.6))));
    }

    @Test
    void itGoesPastOnTheLeftAndEndsBehind() {
        Run.Passed passed = find(scene(foe(7, 0.1, 2, 0.6)));
        assertEquals(7, passed.body());
        Vec3 end = passed.way().getLast();
        // x is the world's, and the left of somebody who looks south.
        assertEquals(0.1, end.x, 1.0E-9);
        assertEquals(2 + 0.3 + 1.1, end.z, 1.0E-9);
        assertTrue(passed.way().get(1).x > 0.1, "left: " + passed.way());
        assertTrue(nearest(passed, box(0.1, 2, 0.6)) >= Pass.GAP - 1.0E-9);
    }

    @Test
    void aLeftHandedBodyTakesTheRightFirst() {
        assertTrue(find(scene(foe(7, 0, 2, 0.6)), 0, true).way().get(1).x < 0);
    }

    @Test
    void itKeepsClearOfThemWhicheverWayItFaces() {
        for (double yaw = -180; yaw < 180; yaw += 7.5) {
            for (double wide : new double[] {0.4, 0.6, 1.4}) {
                Vec3 ahead = Travel.level(new Vec3(0.1, 0, 1.6), yaw);
                AABB other = box(ahead.x, ahead.z, wide);
                Run.Passed passed = find(scene(new Crowd.Body(7, other, true)), yaw, false);
                assertFalse(passed.way().isEmpty(), "at " + yaw);
                double nearest = nearest(passed, other);
                assertTrue(nearest >= Pass.GAP - 1.0E-9, yaw + ": " + nearest);
                // Straight behind them, as the move faces.
                Vec3 behind = passed.way().getLast().subtract(ahead);
                Vec3 back = Travel.level(new Vec3(0, 0, 1), yaw);
                assertEquals(behind.length(), behind.dot(back), 1.0E-9);
                assertTrue(behind.length() >= wide / 2 + 1.1 - 1.0E-9);
            }
        }
    }

    @Test
    void chestToChestItStepsAsideFirst() {
        Run.Passed passed = find(scene(foe(7, 0, 0.65, 0.6)));
        assertEquals(0, passed.way().get(1).z, 1.0E-9);
        assertTrue(nearest(passed, box(0, 0.65, 0.6)) >= 0.04);
    }

    @Test
    void aWallOnTheLeftSendsItRightAndOneOnBothSidesStopsIt() {
        Crowd.Body foe = foe(7, 0, 2, 0.6);
        Scene left = new Scene(List.of(foe), at -> true, at -> at.x < 0.5);
        assertTrue(find(left).way().get(1).x < 0);
        Scene doorway = new Scene(List.of(foe), at -> true, at -> Math.abs(at.x) < 0.5);
        assertSame(Run.Passed.NONE, find(doorway));
        Scene behind = new Scene(List.of(foe), at -> true, at -> at.z < 3);
        assertSame(Run.Passed.NONE, find(behind));
    }

    @Test
    void itNeverLeavesTheGround() {
        Crowd.Body foe = foe(7, 0, 2, 0.6);
        assertSame(Run.Passed.NONE, find(new Scene(List.of(foe), at -> at.z < 3, at -> true)));
        assertTrue(find(new Scene(List.of(foe), at -> at.x < 0.5, at -> true)).way().get(1).x < 0);
    }

    @Test
    void onlyAFoeThatIsNotTooWideIsPassed() {
        assertSame(Run.Passed.NONE, find(scene(new Crowd.Body(7, box(0, 2, 0.6), false))));
        assertSame(Run.Passed.NONE, find(scene(foe(7, 0, 2.5, 1.95))));
        // The first one counts, whoever stands behind them.
        assertSame(
                Run.Passed.NONE,
                find(scene(new Crowd.Body(7, box(0, 1.5, 0.6), false), foe(8, 0, 3, 0.6))));
    }

    @Test
    void inACrowdItNeedsRoomBesideAndBehindTheFirst() {
        Crowd.Body first = foe(7, 0, 2, 0.6);
        assertSame(Run.Passed.NONE, find(scene(first, foe(8, 0, 3.3, 0.6))));
        assertTrue(find(scene(first, foe(8, 0.8, 2, 0.6))).way().get(1).x < 0);
        assertSame(Run.Passed.NONE, find(scene(first, foe(8, 0.8, 2, 0.6), foe(9, -0.8, 2, 0.6))));
        assertEquals(7, find(scene(first, foe(8, 0, 5, 0.6))).body());
    }

    @Test
    void theBodyGoesAsMuchOfTheWayAsTheStepHasGoneOfItsOwn() {
        Run.Passed passed = find(scene(foe(7, 0, 2, 0.6)));
        Run run = run(false).passing(passed);
        assertTrue(run.passes());
        assertEquals(Vec3.ZERO, run.passedBy(2));
        assertEquals(0, passed.way().getLast().distanceTo(run.passedBy(9)), 1.0E-9);
        assertEquals(0, passed.way().getLast().distanceTo(run.passedBy(20)), 1.0E-9);
        double all = 0;
        for (int i = 1; i < passed.way().size(); i++) {
            all += passed.way().get(i).distanceTo(passed.way().get(i - 1));
        }
        // A third of the step by tick 4, and a third of the way.
        Vec3 third = run.passedBy(4);
        assertEquals(all / 3, third.length(), 1.0E-9);
        assertEquals(third, Travel.gone(run, 2, 4, 123));
        // And never a jump: no tick goes further than the fastest part of the step would.
        for (int tick = 2; tick < 9; tick++) {
            double far = Travel.gone(run, tick, tick + 1, 0).length();
            assertTrue(far <= all / 3 / 2 + 1.0E-9, tick + ": " + far);
        }
        assertFalse(run(false).passing(Run.Passed.NONE).passes());
        assertEquals(
                new Vec3(0, 0, 1).x,
                Travel.gone(run(false).passing(Run.Passed.NONE), 2, 4, 0).x,
                1.0E-9);
    }

    @Test
    void itTurnsToThemTheShortestWayNoFasterThanTheFileSaysAndWithoutAJump() {
        for (double side : new double[] {-1, 1}) {
            Run run = run(false).passing(new Run.Passed(7, List.of(Vec3.ZERO, new Vec3(0, 0, 3))));
            Vec3 mark = new Vec3(side * 0.01, 0, -3);
            Stand stand = new Stand(Vec3.ZERO, 0, 12);
            // The look is elsewhere all the while, and counts for nothing.
            Stand look = new Stand(Vec3.ZERO, 77, -30);
            List<Double> turns = new ArrayList<>();
            for (long tick = 1; tick <= 20; tick++) {
                assertEquals(tick >= 4 && tick <= 20, Travel.faces(run, tick), "tick " + tick);
                if (!Travel.faces(run, tick)) {
                    continue;
                }
                Stand next = Travel.turned(run, stand, look, tick, mark);
                turns.add(Mth.wrapDegrees(next.yaw() - stand.yaw()));
                assertEquals(12, next.pitch());
                stand = next;
            }
            double all = 0;
            double last = 0;
            for (double turn : turns) {
                assertTrue(turn * -side >= 0, "the short way: " + turns);
                assertTrue(Math.abs(turn) <= 20 + 1.0E-9, "too fast: " + turns);
                assertTrue(Math.abs(Math.abs(turn) - last) <= 7.5, "a jerk: " + turns);
                last = Math.abs(turn);
                all += turn;
            }
            assertEquals(180, Math.abs(all), 0.2, "" + turns);
        }
    }

    @Test
    void withoutThemOrOutsideItsTimeItDoesNotTurn() {
        Run run = run(false).passing(new Run.Passed(7, List.of(Vec3.ZERO, new Vec3(0, 0, 3))));
        Stand stand = new Stand(Vec3.ZERO, 0, 0);
        Stand look = new Stand(Vec3.ZERO, 50, 0);
        assertEquals(0, Travel.turned(run, stand, look, 8, null).yaw());
        assertEquals(0, Travel.turned(run, stand, look, 2, new Vec3(3, 0, 0)).yaw());
        // A node that passed nobody leaves the turn to the look's own rule.
        Run plain = run(false).passing(Run.Passed.NONE);
        assertFalse(Travel.faces(plain, 8));
        assertNull(run(false).passed());
    }

    @Test
    void theMessageCarriesTheWay() {
        Run.Passed passed = find(scene(foe(7, 0.1, 2, 0.6)));
        for (Run run :
                List.of(
                        run(false),
                        run(false).passing(Run.Passed.NONE),
                        run(false).passing(passed))) {
            RunMessage sent = RunMessage.of(3, 4, run, new Stand(new Vec3(1, 2, 3), 10, 0), 1);
            FriendlyByteBuf wire = new FriendlyByteBuf(Unpooled.buffer());
            RunMessage.CODEC.encode(wire, sent);
            RunMessage got = RunMessage.CODEC.decode(wire);
            assertEquals(0, wire.readableBytes());
            if (run.passed() == null) {
                assertNull(got.passed());
            } else {
                assertTrue(run.passed().same(got.passed()), got.passed() + " for " + run.passed());
            }
        }
    }

    @Test
    void mistakesAreNamed() {
        assertTrue(
                refused(MOVE.replace("\"step\": [[2, 0, 0, 0], [4, 0, 0, 1], [9, 0, 0, 3]],", ""))
                        .contains("pass: needs a step"));
        assertTrue(
                refused(
                                MOVE.replace(
                                        "\"pass\": {\"reach\": 3.5, \"behind\": 1.1, \"wide\": 1.6},",
                                        ""))
                        .contains(
                                "face: [first, end, degrees] must lie within a node with a pass"));
        assertTrue(refused(MOVE.replace("[3, 20, 20]", "[3, 20, -60]")).contains("face:"));
        assertTrue(refused(MOVE.replace("[3, 20, 20]", "[3, 28, 20]")).contains("face:"));
        assertTrue(
                refused(MOVE.replace("\"wide\": 1.6", "\"wide\": 1.6, \"side\": \"up\""))
                        .contains("left or right"));
        assertTrue(refused(MOVE.replace("\"reach\": 3.5", "\"reach\": -30")).contains("reach"));
    }

    @Test
    void longRollStretchesTheStrokeWithTheFeet() throws java.io.IOException {
        String path = "roll/dagger/slop_combat/dagger";
        var id = ResourceLocation.parse("slop_combat:" + path);
        var graph = read("graph/" + path, Graph.CODEC);
        var profile = read("profile/" + path, Profile.CODEC);
        Plan plan = new Plan(id, graph, Map.of(), profile);
        for (int ticks = 2; ticks <= 40; ticks++) {
            var ask = new Ask(id, 20.0 / ticks, 1, 1, false, Set.of(), Steering.NONE);
            var roll =
                    Run.at(
                            1,
                            plan,
                            ask,
                            "tuck",
                            -1,
                            io.github.virtuouz.slop.combat.api.StepWay.NONE,
                            0,
                            0,
                            0,
                            false);
            assertEquals(ticks, roll.end(), 1e-6);
            assertEquals(2, roll.tick(ticks * .25), 1e-6);
            assertEquals(6, roll.tick(ticks * .75), 1e-6);
        }
    }

    @Test
    void besideNeedsRoomAndReachesTheFrozenMarkOnTheClipClock() throws java.io.IOException {
        String path = "roll/dagger/slop_combat/dagger";
        var id = ResourceLocation.parse("slop_combat:" + path);
        var file =
                Graph.CODEC
                        .encodeStart(JsonOps.INSTANCE, read("graph/" + path, Graph.CODEC))
                        .getOrThrow()
                        .getAsJsonObject();
        var node = file.getAsJsonObject("nodes").getAsJsonObject("reversal");
        var pass = node.getAsJsonObject("pass");
        pass.add(
                "beside",
                JsonParser.parseString(
                        """
                        {"offset":0.8,"lane":0.3,"tick":3}
                        """));
        node.add("step", JsonParser.parseString("[[0,0,0,0],[1,0,0,0],[6,0,0,5.5],[12,0,0,5.5]]"));
        Plan plan =
                new Plan(
                        id,
                        graph(file.toString()),
                        Map.of(),
                        read("profile/" + path, Profile.CODEC));
        var start = new Stand(Vec3.ZERO, 0, 0);
        var scene = scene(foe(7, .7, 3, .6));
        for (boolean mirrored : List.of(false, true)) {
            var ask = new Ask(id, 2, 1, 1, mirrored, Set.of(), Steering.NONE);
            var dash =
                    Run.at(
                            2,
                            plan,
                            ask,
                            "reversal",
                            -1,
                            io.github.virtuouz.slop.combat.api.StepWay.NONE,
                            10,
                            0,
                            0,
                            false);
            var clear = scene();
            var route = Pass.find(dash, start, OWN, .6, scene, clear);
            assertEquals(7, route.body());
            var run = dash.passing(route);
            assertEquals(0, run.passedBy(run.time(1)).length(), 1e-6);
            var middle = run.passedBy(run.time(3));
            assertEquals(.7 + (mirrored ? -.8 : .8), middle.x, 1e-6);
            assertEquals(3, middle.z, 1e-6);
            assertEquals(4.15, run.passedBy(run.time(6)).z, 1e-6);
            assertEquals(run.passedBy(run.time(6)), run.passedBy(run.time(10)));
            var wire = new FriendlyByteBuf(Unpooled.buffer());
            RunMessage.CODEC.encode(wire, RunMessage.of(3, 4, run, start, 11));
            var replay =
                    RunMessage.CODEC
                            .decode(wire)
                            .run(key -> java.util.Optional.of(plan), 11)
                            .orElseThrow();
            assertTrue(middle.distanceTo(replay.passedBy(replay.time(3))) < 1e-5);
            var wall = new Scene(List.of(), at -> true, at -> at.z < 2);
            var pit = new Scene(List.of(), at -> at.z < 3.5, at -> true);
            for (var blocked : List.of(wall, pit))
                assertSame(Run.Passed.NONE, Pass.find(dash, start, OWN, .6, scene, blocked));
            for (var other : List.of(foe(8, 1, 2, .6), foe(8, 0, 4.4, .6)))
                assertSame(Run.Passed.NONE, Pass.find(dash, start, OWN, .6, scene(other), clear));
        }
        for (int tick : List.of(1, 6)) {
            pass.getAsJsonObject("beside").addProperty("tick", tick);
            assertTrue(refused(file.toString()).contains("beside.tick"));
        }
    }

    @Test
    void perfectDodgeFreezesALineAndTurnsOnlyAfterTheStep() throws java.io.IOException {
        String path = "roll/dagger/slop_combat/dagger";
        var id = ResourceLocation.parse("slop_combat:" + path);
        var graph = read("graph/" + path, Graph.CODEC);
        var profile = read("profile/" + path, Profile.CODEC);
        Plan plan = new Plan(id, graph, Map.of(), profile);
        var ask = new Ask(id, 2, 1, 1, false, Set.of(), Steering.NONE);
        var dash =
                Run.at(
                        2,
                        plan,
                        ask,
                        "reversal",
                        -1,
                        io.github.virtuouz.slop.combat.api.StepWay.NONE,
                        0,
                        0,
                        0,
                        false);
        var start = new Stand(Vec3.ZERO, 0, 0);
        var scene = scene(foe(7, .24, 3, .6));
        var passed = Pass.find(dash, start, OWN, .6, scene, scene);
        assertEquals(7, passed.body());
        assertEquals(2, passed.way().size());
        dash = dash.passing(passed);
        assertEquals(0, dash.passedBy(3).x, 1e-6);
        assertEquals(4.15, dash.passedBy(6).z, 1e-6);
        assertFalse(Travel.faces(dash, 6));
        assertTrue(Travel.faces(dash, 7));
        var moved = new Stand(dash.passedBy(6), 0, 0);
        for (int tick = 7; tick <= 12; tick++) {
            moved = Travel.turned(dash, moved, moved, tick, new Vec3(-.4, 1, 3));
        }
        assertTrue(Math.abs(moved.yaw()) > 150);
        assertEquals(dash.passedBy(6), moved.feet());
    }

    private static <T> T read(String name, com.mojang.serialization.Codec<T> codec)
            throws java.io.IOException {
        try (var input =
                PassTest.class.getResourceAsStream(
                        "/data/slop_combat/slop_combat/" + name + ".json")) {
            return codec.parse(
                            JsonOps.INSTANCE,
                            JsonParser.parseString(
                                    new String(
                                            input.readAllBytes(),
                                            java.nio.charset.StandardCharsets.UTF_8)))
                    .getOrThrow();
        }
    }
}
