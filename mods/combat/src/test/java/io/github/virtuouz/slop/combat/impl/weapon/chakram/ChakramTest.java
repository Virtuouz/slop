package io.github.virtuouz.slop.combat.impl.weapon.chakram;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.move.*;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ChakramTest {
    private static org.joml.Vector3d centre(Graph.Node node, Track ring, double tick) {
        // The runner is interpolated between server ticks on the picture clock.
        double t = tick - node.from();
        var a = node.step().get(4 * (int) Math.floor(t)).at();
        var b = node.step().get(4 * (int) Math.ceil(t)).at();
        var origin = a.lerp(b, t - Math.floor(t));
        return ring.at(tick).point(new Vec3(0, 0, .3125)).add(origin.x, origin.y, origin.z);
    }

    @Test
    void installedGraph() throws Exception {
        var data =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/main/resources/data/slop_combat/slop_combat");
        var paths = new HashMap<ResourceLocation, BladePath>();
        for (String name : new String[] {"main", "special"}) {
            var graph =
                    Graph.CODEC
                            .parse(
                                    JsonOps.INSTANCE,
                                    JsonParser.parseString(
                                            Files.readString(
                                                    data.resolve(
                                                            "graph/chakram/" + name + ".json"))))
                            .getOrThrow();
            for (var node : graph.nodes().values()) {
                var clip = node.clip();
                if (!paths.containsKey(clip))
                    paths.put(
                            clip,
                            BladePath.CODEC
                                    .parse(
                                            JsonOps.INSTANCE,
                                            JsonParser.parseString(
                                                    Files.readString(
                                                            data.resolve(
                                                                    "path/"
                                                                            + clip.getPath()
                                                                            + ".json"))))
                                    .getOrThrow());
                if (node.thrown().isPresent()) {
                    var tracks = paths.get(clip).tracks();
                    var hand = tracks.get("main").keys();
                    var free = tracks.get("flying").keys();
                    var flight = node.thrown().orElseThrow();
                    // The model face is local +X. Test it between authored
                    // keys too, including the last tick drawn from the clip.
                    var ring = tracks.get("flying");
                    double first = node.from() + flight.leave();
                    double last = node.from() + node.ticks();
                    for (int frame = (int) Math.ceil(first * 3); frame <= last * 3; frame++) {
                        double t = frame / 3.0;
                        var axis = ring.at(t).turn().transform(new org.joml.Vector3d(1, 0, 0));
                        if (!clip.getPath().endsWith("jump") && !clip.getPath().endsWith("/grind"))
                            assertTrue(
                                    axis.y >= Math.cos(Math.PI / 4) - .0001,
                                    clip + " bank at " + t);
                        var velocity =
                                centre(node, ring, Math.min(t + 1.0 / 3, last))
                                        .sub(
                                                centre(
                                                        node,
                                                        ring,
                                                        Math.max(
                                                                t - 1.0 / 3,
                                                                Math.ceil(first * 3) / 3)));
                        if (velocity.lengthSquared() > 1e-10) {
                            velocity.normalize();
                            double error = Math.asin(Math.abs(axis.dot(velocity)));
                            assertTrue(error <= Math.toRadians(10), clip + " edge at " + t);
                        }
                    }
                    // The target's shared contact cry follows its red flash.
                    // A second direct graph sound plays at packet receipt.
                    for (var blow : node.blows()) {
                        if (blow.track().equals("flying")) assertTrue(blow.sound().isEmpty());
                    }
                    for (double t : new double[] {flight.leave(), flight.back()}) {
                        int i = (int) Math.round(4 * (node.from() + t));
                        var a = hand.get(i);
                        var b = free.get(tracks.get("flying").before(node.from() + t));
                        assertEquals(a.tick(), b.tick());
                        assertEquals(a.x(), b.x());
                        assertEquals(a.y(), b.y());
                        assertEquals(a.z(), b.z());
                        assertEquals(a.qw(), b.qx());
                        assertEquals(a.qz(), b.qy());
                        assertEquals(-a.qy(), b.qz());
                        assertEquals(-a.qx(), b.qw());
                    }
                    assertTrue(node.blows().stream().anyMatch(b -> b.track().equals("flying")));
                    // Pausing the actor also pauses its detached item on screen.
                    for (var blow : node.blows())
                        assertEquals(0.0, blow.impact().hitStop().orElseThrow().doubleValue());
                }
                for (var blow : node.blows())
                    assertTrue(
                            blow.track().equals("main")
                                    || node.thrown()
                                            .filter(f -> f.track().equals(blow.track()))
                                            .isPresent(),
                            blow.id());
                assertTrue(node.blows().stream().noneMatch(Graph.Blow::interrupts));
            }
            var plan =
                    Plan.of(
                                    ResourceLocation.parse("slop_combat:chakram/" + name),
                                    graph,
                                    paths::get)
                            .getOrThrow();
            // Check actual held and detached sockets in the same coordinate
            // systems as stock loadouts, for both main arms.
            for (var id : graph.nodes().keySet()) {
                var node = plan.node(id);
                var clip =
                        Clip.read(
                                Files.readAllBytes(
                                        data.getParent()
                                                .getParent()
                                                .getParent()
                                                .resolve(
                                                        "assets/slop_combat/slop_combat/clip/"
                                                                + node.clip().getPath()
                                                                + ".clip")));
                assertTrue(clip.ticks() >= node.from() + node.ticks());
                for (boolean mirror : new boolean[] {false, true}) {
                    var take = clip.take();
                    assertTrue(
                            take.item(take.pose(node.from(), mirror), node.from(), mirror)
                                    .main()
                                    .fist()
                                    .isFinite());
                    var wish =
                            new Ask(
                                    plan.id(),
                                    1.4,
                                    1,
                                    1,
                                    mirror,
                                    java.util.Set.of(),
                                    Steering.NONE);
                    var visit = Run.at(1, plan, wish, id, -1, StepWay.NONE, 0, 0, 0, false);
                    if (name.equals("special")) {
                        var initial = new Stand(Vec3.ZERO, 0, 0);
                        var aim = new Stand(Vec3.ZERO, 75, -20);
                        assertEquals(aim, Travel.turned(visit, initial, aim, 1));
                        if (node.thrown().isPresent()) {
                            long released =
                                    (long) Math.ceil(visit.time(node.thrown().get().leave()));
                            assertEquals(aim, Travel.turned(visit, aim, initial, released + 1));
                        }
                    }
                    for (var blow : node.blows()) {
                        var side = plan.side(node, blow);
                        boolean flying =
                                node.thrown()
                                        .filter(t -> t.track().equals(blow.track()))
                                        .isPresent();
                        var edge =
                                visit.edge(
                                        blow,
                                        new Stand(Vec3.ZERO, 0, 0),
                                        visit.time((blow.at().first() + blow.at().end()) * .5));
                        assertTrue(flying || side.track().equals(blow.track()), blow.id());
                        assertEquals(Graph.Side.MAIN, side);
                        assertFalse(edge.isEmpty());
                        assertTrue(edge.stream().allMatch(v -> Double.isFinite(v.lengthSqr())));
                        if (node.thrown().isEmpty())
                            assertTrue(blow.swing().isPresent() && blow.contact().isPresent());
                    }
                }
            }
            assertEquals(1, graph.buffer().orElseThrow());
            if (name.equals("special")) {
                assertTrue(graph.nodes().get("special").blows().isEmpty());
                assertTrue(graph.nodes().get("grind").blows().isEmpty());
                assertEquals(3, graph.nodes().get("grind_release").blows().size());
                var release = graph.nodes().get("release");
                assertEquals(3, release.blows().size());
                var flight = release.thrown().orElseThrow();
                assertEquals(flight.leave(), flight.lock().orElseThrow());
                double through = flight.leave();
                for (var blow : release.blows()) {
                    assertEquals(through, blow.at().first());
                    through = blow.at().end();
                }
                assertEquals(flight.back(), through);
            } else {
                var ask = new Ask(plan.id(), 1.4, 1, 1, false, java.util.Set.of(), Steering.NONE);
                var run = Run.begin(1, plan, ask, 0, r -> true).orElseThrow();
                for (int i = 0; i < 2; i++)
                    run =
                            Rules.link(run, Graph.Input.LIGHT, Steering.NONE, run.end())
                                    .orElseThrow();
                for (int i = 0; i < 6; i++) {
                    assertEquals("main_cast" + i, run.node());
                    assertTrue(
                            Rules.link(run, Graph.Input.LIGHT, Steering.NONE, run.end())
                                    .isPresent());
                    var lane = Steering.of(0, i % 2 == 0 ? -1 : 1);
                    assertTrue(Rules.link(run, Graph.Input.LIGHT, lane, run.end() - 2).isEmpty());
                    assertTrue(Rules.link(run, Graph.Input.LIGHT, lane, run.end() + 2).isEmpty());
                    run = Rules.link(run, Graph.Input.LIGHT, lane, run.end()).orElseThrow();
                }
                assertEquals(
                        "main_cast5",
                        Rules.link(run, Graph.Input.LIGHT, Steering.of(0, -1), run.end())
                                .orElseThrow()
                                .node());
                assertEquals(
                        "main_finish",
                        Rules.link(run, Graph.Input.LIGHT, Steering.NONE, run.end())
                                .orElseThrow()
                                .node());
                for (String kind : new String[] {"main", "rebound"}) {
                    double t = 0;
                    String key = kind;
                    for (int end : new int[] {12, 20, 46, 74, 100, 124, 146, 166, 186, 206}) {
                        var n = graph.nodes().get(key);
                        assertEquals(t, n.from());
                        t += n.ticks();
                        assertEquals(end, t);
                        if (end >= 46 && end <= 186)
                            assertEquals(n.ticks() - 1, n.thrown().orElseThrow().back());
                        if (end < 206) key = n.links().getLast().to();
                    }
                }
            }
        }
    }

    @Test
    void recoilOnlyMovesTheReceivingLane() {
        var play = new Rally();
        assertTrue(play.catchAt(1, 2, false, true, 0, true, true, true));
        assertEquals(1, play.steps);
        assertFalse(play.catchAt(1.01, 2, false, true, 0, true, true, true));
        assertEquals(0, play.steps);
        assertFalse(play.catchAt(0, 2, false, false, 0, true, true, true));
        assertFalse(play.catchAt(0, 2, false, true, 2, true, true, true));
        assertFalse(play.catchAt(0, 2, false, true, 0, false, true, true));
        assertFalse(play.catchAt(0, 2, false, true, 0, true, false, true));
        assertFalse(play.catchAt(0, 2, false, true, 0, true, true, false));
    }

    @Test
    void blockedCrossingLosesTheCast() {
        assertFalse(Rally.crossed(1.5, 0));
        assertFalse(Rally.crossed(1.5, -1));
        assertTrue(Rally.crossed(1.5, .3));
        assertTrue(Rally.crossed(0, 0)); // stationary charged release
    }

    @Test
    void twoPlayersAndLoss() {
        var a = new Rally();
        var b = new Rally();
        for (int i = 1; i <= 7; i++) {
            assertTrue(a.receive(-1, .25, true, true));
            assertEquals(Math.min(i, 5), a.steps);
        }
        assertEquals(1.8, a.payoff(.16), 1e-6);
        assertEquals(0, b.steps);
        assertTrue(b.receive(1, 0, true, true));
        assertFalse(a.receive(0, 0, true, false));
        assertEquals(0, a.steps);
        assertEquals(1, b.steps);
        assertFalse(b.receive(0, 0, false, true));
        assertEquals(0, b.steps);
        assertFalse(a.receive(2, 0, true, true));
        assertFalse(a.receive(-2, 0, true, true));
        assertFalse(a.receive(0, .26, true, true));
    }

    @Test
    void redirectedBossHitConsumesOneBank() {
        var a = new Rally();
        a.receive(0, 0, true, true);
        a.launch(false);
        a.spendBank();
        assertFalse(a.available(UUID.randomUUID()));
        a.receive(0, 0, true, true);
        a.launch(false);
        a.spendBank();
        assertTrue(a.contact(UUID.randomUUID(), 1, true));
        assertFalse(a.available(UUID.randomUUID()));
    }

    @Test
    void banksAndReversal() {
        var a = new Rally();
        var target = UUID.randomUUID();
        a.launch(false);
        assertTrue(a.contact(target, 1, false));
        assertFalse(a.contact(target, 6, false));
        assertFalse(a.contact(UUID.randomUUID(), 6, true));
        a.turn();
        assertFalse(a.contact(target, 5, false));
        assertTrue(a.contact(target, 6, false));
        a.turn();
        assertFalse(a.contact(target, 12, false));
        for (int i = 1; i <= 5; i++) {
            a.receive(0, 0, true, true);
            a.launch(false);
            for (int j = 0; j < i; j++) assertTrue(a.contact(UUID.randomUUID(), 30, true));
            assertFalse(a.contact(UUID.randomUUID(), 30, true));
        }
        a.launch(true);
        assertTrue(a.contact(target, 1, true));
        assertFalse(a.available(target));
        assertTrue(a.contact(UUID.randomUUID(), 2, true));
        assertFalse(a.available(UUID.randomUUID()));
    }

    @Test
    void extraContactsNeedTheirOwnPassAndBudget() {
        var flight = new Rally();
        var first = UUID.randomUUID();
        flight.launch(false);
        assertTrue(flight.sweep(first, 1));
        assertFalse(flight.sweep(UUID.randomUUID(), 2));
        flight.turn();
        assertTrue(flight.sweep(first, 7));
        assertTrue(flight.receive(0, 0, true, true));
        flight.launch(false);
        assertTrue(flight.sweep(first, 11));
        assertTrue(flight.sweep(UUID.randomUUID(), 12));
        assertFalse(flight.sweep(UUID.randomUUID(), 13));
    }
}
