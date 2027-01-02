package io.github.virtuouz.slop.combat.impl.weapon.glaive;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule.PressResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class GlaiveTest {
    private Graph graph(String name) throws Exception {
        var file =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/main/resources/data/slop_combat/slop_combat/graph/glaive",
                        name + ".json");
        return Graph.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file)))
                .getOrThrow();
    }

    @Test
    void chargeClock() throws Exception {
        var g = graph("main");
        for (var key : new String[] {"spring", "rush"}) {
            assertEquals(2, Glaive.plant(key).tick() - g.nodes().get(key).from(), .001);
            for (int i = 0; i <= 37; i++) {
                int level = Math.clamp(i - 2, 0, 15);
                assertEquals(level, Glaive.level(i));
                assertEquals(key + "_" + level, g.charges().get(key).level(i).node());
                assertTrue(g.nodes().get(key + "_" + level).stride().height(2) > .05);
            }
        }
    }

    @Test
    void twoPlayersCanReleaseAndCancelIndependently() {
        var a = planted();
        var b = planted();
        a.charge("spring", 1, 1);
        assertNull(a.exit);
        a.charge("spring", 2, 1);
        b.charge("rush", 2, Double.POSITIVE_INFINITY);
        assertEquals("spring_0", a.exit);
        assertNull(b.exit);
        b.retire(11, true, true, false);
        b.charge("rush", 11, 11);
        assertNull(b.exit);
        assertNull(b.brace);
    }

    @Test
    void releaseKeepsTheBowAcrossTheClockBoundary() {
        for (var key : new String[] {"spring", "rush"}) {
            assertTrue(ShaftBend.picture(key, 20.75) >= .99);
            for (int i = 1; i <= 15; i++) {
                var release = key + "_" + i;
                double start = ShaftBend.picture(release, 0);
                assertEquals(Math.max(.13, i / 15.), start);
                assertEquals(start, ShaftBend.picture(release, -.67));
                assertEquals(start / 2, ShaftBend.picture(release, 1.25));
                assertEquals(0, ShaftBend.picture(release, 2.5));
            }
        }
        assertEquals(0, ShaftBend.picture("dodge", 0));
    }

    @Test
    void replantOwnsItsWholeFirstSixTicks() {
        for (var node : new String[] {"floor_2", "main_2"}) {
            assertTrue(Glaive.replant(node));
            var p = Glaive.plant(node);
            assertEquals(6, p.release() - p.tick());
        }
        assertFalse(Glaive.replant("main_launch"));
    }

    @Test
    void fullBendHasAFiniteHoldAndAReleaseOnEveryTick() {
        for (int tick = 2; tick <= 37; tick++) {
            var state = planted();
            state.charge("spring", tick, tick);
            assertEquals("spring_" + Math.min(15, tick - 2), state.exit);
        }
        var state = planted();
        state.charge("rush", 36, Double.POSITIVE_INFINITY);
        assertNull(state.exit);
        state.charge("rush", 37, Double.POSITIVE_INFINITY);
        assertEquals("rush_15", state.exit);
    }

    @Test
    void equalWoodLengthAtEveryRelease() {
        var p = net.minecraft.world.phys.Vec3.ZERO;
        var axis = new net.minecraft.world.phys.Vec3(0, 1, 0);
        var away = new net.minecraft.world.phys.Vec3(0, 0, 1);
        for (int i = 0; i <= 140; i++) {
            var points = ShaftBend.stations(p, axis, away, 1.6, ShaftBend.amount(i / 4.0));
            assertEquals(p, points[0]);
            for (int k = 0; k < 8; k++) assertEquals(.2, points[k].distanceTo(points[k + 1]), 1e-6);
            if (i >= 60) assertEquals(.32, points[4].z, .015);
            assertEquals(.9, ShaftBend.along(points, 2.5).distanceTo(points[8]), 1e-5);
        }
    }

    @Test
    void route() throws Exception {
        var nodes = graph("main").nodes();
        assertEquals(1, nodes.get("main").blows().size());
        assertEquals(2, nodes.get("main_second").blows().size());
        double last = 0;
        for (String key : new String[] {"relay_launch", "relay_2", "relay_3", "relay_4"}) {
            var node = nodes.get(key);
            double top =
                    node.stride().lift().stream()
                            .mapToDouble(Graph.Height::blocks)
                            .max()
                            .orElseThrow();
            assertTrue(top > last + .45);
            last = top;
        }
        assertTrue(nodes.get("relay_4").links().isEmpty());
        assertEquals(2, graph("main").charges().size());
    }

    private Run begin(Graph.From from) throws Exception {
        var id = ResourceLocation.parse("slop_combat:glaive/main");
        var plan = new Plan(id, graph("main"), Map.of());
        var ask = new Ask(id, 1.2, 1, 1, false, Set.of(from), Steering.NONE);
        return Run.begin(1, plan, ask, 0, r -> true).orElseThrow();
    }

    private Run press(Run run, int forward, int left) {
        return Rules.link(run, Graph.Input.LIGHT, Steering.of(forward, left), run.end() - 1)
                .orElseThrow();
    }

    @Test
    void mainNeedsThreeTaps() throws Exception {
        var opening = begin(Graph.From.GROUND);
        assertTrue(Rules.link(opening, Graph.Input.LIGHT, Steering.NONE, 3).isEmpty());
        assertTrue(Rules.link(opening, Graph.Input.HEAVY, Steering.NONE, 11).isEmpty());
        var second = press(opening, 0, 0);
        assertEquals("main_second", second.node());
        var launch = press(second, 0, 0);
        assertEquals(31, launch.start(), .001);
        assertEquals("main_launch", launch.node());
        assertEquals("main_2", press(launch, 0, -1).node());
        assertEquals("air_back", press(launch, 0, 0).node());
    }

    @Test
    void relayRequiresFreshDirectionAtEachPlant() throws Exception {
        var one = press(press(begin(Graph.From.CROWD), 0, 0), 0, 0);
        var two = press(one, 0, -1);
        assertTrue(Rules.link(two, Graph.Input.LIGHT, Steering.NONE, two.end() - 1).isEmpty());
        assertTrue(Rules.link(two, Graph.Input.LIGHT, Steering.of(-1, 0), two.end() - 5).isEmpty());
        assertTrue(Rules.link(two, Graph.Input.LIGHT, Steering.of(-1, 0), two.end() + 1).isEmpty());
        var three = press(two, -1, 0);
        var four = press(three, 0, 1);
        int i = 0;
        for (var run : new Run[] {one, two, three, four}) {
            assertEquals(
                    new double[] {2.5, 3.5, 4, 5}[i++],
                    run.part().stride().lift().stream()
                            .mapToDouble(Graph.Height::blocks)
                            .max()
                            .orElseThrow(),
                    .001);
        }
        assertEquals("relay_4", four.node());
        assertTrue(four.part().links().isEmpty());
    }

    @Test
    void threeFloorDrivesNeedSeparateInputs() throws Exception {
        var one = press(press(begin(Graph.From.GROUND), 0, 0), 0, 0);
        var two = press(one, 0, 1);
        assertEquals("floor_2", two.node());
        assertTrue(Rules.link(two, Graph.Input.LIGHT, Steering.NONE, two.end() - 1).isEmpty());
        var three = press(two, 0, -1);
        assertEquals("main_2", three.node());
        for (var run : new Run[] {one, two, three}) {
            var plant = Glaive.plant(run.node());
            assertFalse(plant.body());
            double contact = plant.tick() - run.part().from();
            assertTrue(run.part().stride().height(contact + 3) > .05);
        }
    }

    @Test
    void onlyCleanAirCutsEarnTheRake() {
        var s = new Glaive.State();
        String drive = "climb_drive_launch";
        assertEquals(1, Glaive.rake(s, drive, 42, false, true, false, true));
        s.released = true;
        assertEquals(1, Glaive.rake(s, drive, 38, false, true, false, true));
        assertEquals(1, Glaive.rake(s, drive, 42, true, true, false, true));
        assertEquals(1, Glaive.rake(s, drive, 42, false, false, false, true));
        assertEquals(1.95, Glaive.rake(s, drive, 42, false, false, true, false));
        assertEquals(1.1, Glaive.rake(s, "main_launch", 42, false, true, false, true));
        assertEquals(1.35, Glaive.rake(s, drive, 42, false, true, false, true));
        s.exit = "catch";
        assertEquals(1, Glaive.rake(s, drive, 42, false, true, false, true));
    }

    @Test
    void bossDriveAddsOnlyTheAirWindow() throws Exception {
        var setup = press(begin(Graph.From.BOSS), 0, 0);
        var normal = press(setup, 0, 0);
        var drive = press(setup, 0, -1);
        assertEquals("climb_drive_launch", drive.node());
        assertEquals(Glaive.plant(normal.node()), Glaive.plant(drive.node()));
        assertEquals(
                normal.part().blows().getFirst().damage(),
                drive.part().blows().getFirst().damage());
        assertEquals(normal.part().blows().size(), drive.part().blows().size());
        assertTrue(
                drive.part().blows().getLast().at().first()
                        < normal.part().blows().getLast().at().first());
    }

    @Test
    void bossClimbsWithoutHold() throws Exception {
        var run = press(press(begin(Graph.From.BOSS), 0, 0), 0, 0);
        for (int left : new int[] {1, -1, 1}) {
            run = press(run, 0, left);
            var plant = Glaive.plant(run.node());
            assertTrue(plant.body());
            assertEquals(6, plant.release() - plant.tick());
            assertEquals(plant.tick(), run.part().from(), .001);
        }
        assertEquals(3, run.part().blows().size());
    }

    @Test
    void playersRecoverIndependentlyOnActualLanding() {
        var a = new Glaive.State();
        var b = new Glaive.State();
        a.miss();
        a.land(10, false, 20);
        assertTrue(a.blocked(70, false));
        a.land(71, true, 20);
        assertFalse(b.blocked(71, false));
        assertTrue(a.blocked(90, false));
        assertFalse(a.blocked(91, false));
    }

    @Test
    void cooldownOnlyBlocksSpecial() {
        var state = new Glaive.State();
        state.ready = 50;
        assertFalse(state.blocked(49, false));
        assertTrue(state.blocked(49, true));
        assertFalse(state.blocked(50, true));
    }

    private Glaive.State planted() {
        var state = new Glaive.State();
        state.brace =
                new io.github.virtuouz.slop.combat.impl.weapon.Head.Contact(
                        net.minecraft.world.phys.Vec3.ZERO, null, net.minecraft.core.BlockPos.ZERO);
        return state;
    }

    @Test
    void interruptedDriveCannotResume() {
        var state = planted();
        assertFalse(state.retire(2, true, true, true));
        assertNotNull(state.brace);
        assertTrue(state.retire(3, true, true, false));
        assertNull(state.brace);
    }

    @Test
    void deathRemovesBraceAndPendingRecovery() {
        var state = planted();
        state.ready = 100;
        assertTrue(state.retire(4, false, true, true));
        assertNull(state.brace);
    }

    @Test
    void unequipClearsPoleButKeepsSpentCooldown() {
        var state = planted();
        state.ready = 60;
        assertFalse(state.retire(50, true, false, true));
        assertNull(state.brace);
        assertTrue(state.retire(60, true, false, false));
    }

    @Test
    void onlyBossCanSupplyLowBodyStep() {
        assertFalse(Glaive.supports(false, false, .5));
        assertTrue(Glaive.supports(false, false, .8));
        assertFalse(Glaive.supports(true, false, .9));
        assertTrue(Glaive.supports(true, true, .24));
    }

    @Test
    void eachPlantMatchesTheSampleClock() throws Exception {
        for (String type : new String[] {"main", "special"}) {
            for (var e : graph(type).nodes().entrySet()) {
                var plant = Glaive.plant(e.getKey());
                if (plant == null) continue;
                var node = e.getValue();
                assertTrue(node.from() <= plant.tick());
                assertTrue(plant.release() <= node.from() + node.ticks());
                if (plant.body()) assertTrue(plant.release() - plant.tick() <= 6);
            }
        }
    }

    @Test
    void braceReachAndBothHandsUseTheSameWorldClock(@org.junit.jupiter.api.io.TempDir Path root)
            throws Exception {
        Path archive =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "art/trial/glaive/game/drawings.tar.xz");
        assertEquals(
                0,
                new ProcessBuilder("tar", "-xJf", archive.toString(), "-C", root.toString())
                        .inheritIO()
                        .start()
                        .waitFor());
        var moves =
                JsonParser.parseString(Files.readString(root.resolve("moves.json")))
                        .getAsJsonObject()
                        .getAsJsonArray("moves");
        int checked = 0;
        for (var item : moves) {
            var move = item.getAsJsonObject();
            if (!move.has("plant") || move.get("plant").isJsonNull()) continue;
            var rows =
                    JsonParser.parseString(
                                    Files.readString(root.resolve(move.get("file").getAsString())))
                            .getAsJsonArray();
            var plants = new com.google.gson.JsonArray();
            if (move.has("plants")) plants.addAll(move.getAsJsonArray("plants"));
            else plants.add(move.get("plant"));
            for (var entry : plants) {
                var plant = entry.getAsJsonObject();
                var point = position(plant.getAsJsonArray("pointXYZ"));
                for (int i = plant.get("tick").getAsInt() * 4;
                        i <= plant.get("releaseTick").getAsInt() * 4;
                        i++) {
                    var row = rows.get(i).getAsJsonObject();
                    var joints = row.getAsJsonObject("tracks");
                    double lift = row.get("lift").getAsDouble();
                    var hips = position(joints.getAsJsonArray("hips"));
                    var butt = position(joints.getAsJsonArray("butt"));
                    assertTrue(
                            point.distanceTo(
                                            new net.minecraft.world.phys.Vec3(hips.x, hips.y, lift))
                                    <= 1.8);
                    assertTrue(
                            point.distanceTo(butt.add(0, 0, lift))
                                    <= plant.get("maxDrift").getAsDouble() + .001);
                    // The curved tip is 5 texels off the shaft centreline.
                    var q = joints.getAsJsonArray("butt");
                    var axis =
                            new org.joml.Quaterniond(
                                            q.get(4).getAsDouble(),
                                            q.get(5).getAsDouble(),
                                            q.get(6).getAsDouble(),
                                            q.get(3).getAsDouble())
                                    .transform(new org.joml.Vector3d(0, 0, 1));
                    var shaft = new net.minecraft.world.phys.Vec3(axis.x, axis.y, axis.z);
                    for (String wrist : new String[] {"wrist.r", "wrist.l"}) {
                        var hand = position(joints.getAsJsonArray(wrist)).subtract(butt);
                        if (move.get("name").getAsString().equals("special") && i < 204) {
                            var wood =
                                    ShaftBend.stations(
                                            net.minecraft.world.phys.Vec3.ZERO,
                                            shaft,
                                            new net.minecraft.world.phys.Vec3(0, 0, 1),
                                            1.559,
                                            1);
                            double distance = wrist.endsWith("r") ? 1.559 : 1.829;
                            assertTrue(hand.distanceTo(ShaftBend.along(wood, distance)) <= .001);
                            continue;
                        }
                        assertTrue(
                                hand.cross(shaft).length() <= .001,
                                move.get("name") + " " + i + " " + wrist);
                    }
                }
                checked++;
            }
        }
        assertTrue(checked >= 20);
    }

    private static net.minecraft.world.phys.Vec3 position(com.google.gson.JsonArray p) {
        return new net.minecraft.world.phys.Vec3(
                p.get(0).getAsDouble(), p.get(1).getAsDouble(), p.get(2).getAsDouble());
    }

    @Test
    void everyWindowHasAnAttachedEdge() throws Exception {
        for (var kind : new String[] {"main", "special"}) {
            var graph = graph(kind);
            var id = ResourceLocation.parse("slop_combat:glaive/" + kind);
            var paths =
                    new java.util.HashMap<
                            ResourceLocation, io.github.virtuouz.slop.combat.impl.move.BladePath>();
            for (var node : graph.nodes().values()) {
                var file =
                        Path.of(
                                System.getProperty("slop.combat.folder"),
                                "src/main/resources/data/slop_combat/slop_combat/path",
                                node.clip().getPath() + ".json");
                paths.put(
                        node.clip(),
                        io.github.virtuouz.slop.combat.impl.move.BladePath.CODEC
                                .parse(
                                        JsonOps.INSTANCE,
                                        JsonParser.parseString(Files.readString(file)))
                                .getOrThrow());
            }
            var plan = Plan.of(id, graph, paths::get).getOrThrow();
            var ask = new Ask(id, 1.2, 1, 1, false, Set.of(Graph.From.GROUND), Steering.NONE);
            for (var entry : graph.nodes().entrySet()) {
                var node = entry.getValue();
                var run =
                        Run.at(
                                1,
                                plan,
                                ask,
                                entry.getKey(),
                                -1,
                                io.github.virtuouz.slop.combat.api.StepWay.NONE,
                                0,
                                0,
                                0,
                                false);
                for (var blow : node.blows()) {
                    assertEquals(plan.side(node, blow).track(), blow.track(), blow.id());
                    var stand =
                            new io.github.virtuouz.slop.combat.impl.move.Stand(
                                    net.minecraft.world.phys.Vec3.ZERO, 0, 0);
                    var edge =
                            run.edge(
                                    blow,
                                    stand,
                                    run.time((blow.at().first() + blow.at().end()) / 2));
                    assertFalse(edge.isEmpty());
                    assertTrue(edge.stream().allMatch(x -> Double.isFinite(x.lengthSqr())));
                }
            }
        }
    }

    @Test
    void bufferAndOneMistakeNeverCutOffAValidPlant() {
        var state = new Glaive.State();
        state.press(PressResult.DISCARDED);
        state.press(PressResult.BUFFERED);
        state.press(PressResult.ACCEPTED);
        assertNull(state.exit);
        state.press(PressResult.DISCARDED);
        assertEquals("catch", state.exit);
        assertNull(Glaive.redirectAt(state, "relay", 9.5));
        assertEquals("catch", Glaive.redirectAt(state, "relay", 10));
        assertEquals("catch", Glaive.redirectAt(state, "relay_second", 2));
    }

    @Test
    void fallbackNodesCannotRestartTheVault() throws Exception {
        for (String kind : new String[] {"main", "special"}) {
            var nodes = graph(kind).nodes();
            assertTrue(nodes.get("catch").blows().isEmpty());
            assertTrue(nodes.get("catch").stride().lift().isEmpty());
            assertEquals(1, nodes.get("plain_jump").blows().size());
            for (String key : new String[] {"catch", "plain_jump"}) {
                assertTrue(nodes.get(key).links().isEmpty());
                assertNull(Glaive.plant(key));
            }
        }
    }
}
