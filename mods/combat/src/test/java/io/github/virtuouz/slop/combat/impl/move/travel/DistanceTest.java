package io.github.virtuouz.slop.combat.impl.move.travel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Track;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class DistanceTest {
    private static final ResourceLocation ID = ResourceLocation.parse("test:keeps");
    private static final Vec3 FROM = new Vec3(0, 0, 0);
    private static final AABB OWN = new AABB(-0.3, 0, -0.3, 0.3, 1.8, 0.3);

    @Test
    void sprintBorrowsFromTheStepWithoutChangingItsReachOrLift() {
        var graph =
                Graph.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        """
                                        {"ways":[{"to":"up"}],"nodes":{"up":{"ticks":8,"clip":"test:up",
                                        "step":[[0,0,0,0],[1,0,0,0.05],[5,0,0,4]],"inherit_speed":true,
                                        "lift":[[0,0],[1,0.5],[4,0]],"blows":[]}}}
                                        """))
                        .getOrThrow();
        var plan = new Plan(ID, graph, Map.of());
        var ask = new Ask(ID, 1.6, 1, 1, false, Set.of(), Steering.NONE);
        Run run = Run.begin(1, plan, ask, 0, r -> true).orElseThrow();
        Vec3 last = new Vec3(0, .9, .28);
        double speed = Travel.speed(run, true, last);
        assertEquals(.28, speed, 1e-8);
        assertEquals(0, Travel.speed(run, false, last));
        assertEquals(2.8, Travel.speed(run, true, last.scale(10)), 1e-8);
        Vec3 first = Travel.gone(run, 0, .25, 0, speed).add(Travel.gone(run, .25, 1, 0, speed));
        assertEquals(.28, first.z, 1e-8);
        assertEquals(.5, first.y, 1e-8);
        assertEquals(4, first.add(Travel.gone(run, 1, 5, 0, speed)).z, 1e-8);
    }

    private static Graph.Blow blow(String id, String track, double first, double end) {
        return new Graph.Blow(
                id, new Graph.Span(first, end), track, "edge", 0.05, 1, 0, false, Optional.empty());
    }

    /**
     * The hand is 0.5 ahead at tick 0 and 0.9 ahead at tick 4, and the blade points ahead and is 1
     * long. What is thrown flies 9 blocks.
     */
    private static double kept(
            Optional<Double> distance, double length, boolean flies, Graph.Blow... blows) {
        Graph.Node node =
                new Graph.Node(
                        4,
                        ID,
                        0,
                        Optional.empty(),
                        List.of(),
                        45,
                        Optional.empty(),
                        List.of(),
                        Map.of(),
                        List.of(),
                        flies
                                ? Optional.of(new Graph.Flight(1, new Graph.Span(2, 4), "n"))
                                : Optional.empty(),
                        Optional.of(
                                new Graph.Throw("thrown", Graph.Side.MAIN, Optional.of(1.0), 1, 4)),
                        List.of(blows),
                        distance);
        Graph graph =
                new Graph(
                        Optional.empty(),
                        List.of(new Graph.WayIn(Optional.empty(), "n", List.of())),
                        Map.of("edge", List.of(new Vec3(0, 0, 0.1), new Vec3(0, 0, 1))),
                        Map.of("n", node),
                        Graph.SHOULDERS,
                        Graph.KEEP);
        BladePath path =
                new BladePath(
                        Map.of(
                                "main",
                                track(0.5F, 0.9F),
                                "off",
                                track(0.5F, 0.9F),
                                "thrown",
                                track(0.5F, 9)));
        Plan plan = Plan.of(ID, graph, id -> path).getOrThrow();
        Ask ask = new Ask(ID, 1, length, 1, false, Set.of(), Steering.NONE);
        return Distance.of(Run.begin(1, plan, ask, 0, leap -> true).orElseThrow());
    }

    private static Track track(float from, float to) {
        return new Track(
                List.of(
                        new Track.Key(0, 0, 1, from, 0, 0, 0, 1),
                        new Track.Key(4, 0, 1, to, 0, 0, 0, 1)));
    }

    @Test
    void itGoesByHowFarTheBladeReaches() {
        assertEquals(0.7 * 1.9, kept(Optional.empty(), 1, false, blow("a", "main", 1, 4)), 1.0E-6);
        assertEquals(0.7 * 2.9, kept(Optional.empty(), 2, false, blow("a", "main", 1, 4)), 1.0E-6);
    }

    @Test
    void theShortestBlowReachesToo() {
        assertEquals(
                0.7 * 1.6,
                kept(Optional.empty(), 1, false, blow("a", "main", 2, 4), blow("b", "off", 0, 1)),
                1.0E-6);
    }

    @Test
    void whatFliesAwayDoesNotCount() {
        assertEquals(
                0.7 * 1.9,
                kept(
                        Optional.empty(),
                        1,
                        false,
                        blow("a", "main", 1, 4),
                        blow("b", "thrown", 1, 4)),
                1.0E-6);
        assertEquals(0, kept(Optional.empty(), 1, false, blow("b", "thrown", 1, 4)));
        assertEquals(0, kept(Optional.empty(), 1, false));
    }

    @Test
    void theFileMaySayIt() {
        assertEquals(0.8, kept(Optional.of(0.8), 2, false, blow("a", "main", 1, 4)));
        assertEquals(0, kept(Optional.of(0.0), 1, false, blow("a", "main", 1, 4)));
    }

    @Test
    void aLeapKeepsNone() {
        assertEquals(0, kept(Optional.empty(), 1, true, blow("a", "main", 1, 4)));
    }

    private static double part(Vec3 move, AABB other) {
        return Distance.part(OWN, FROM, move, 1, List.of(other));
    }

    private static AABB at(double x, double z, double half) {
        return new AABB(x - half, 0, z - half, x + half, 2, z + half);
    }

    @Test
    void itEndsThatFarFromTheirEdge() {
        Vec3 ahead = new Vec3(0, 0, 2);
        assertEquals(0.35, part(ahead, at(0, 2, 0.3)), 1.0E-4);
        assertEquals(0.35, part(ahead, at(0, 3.7, 2)), 1.0E-4);
        assertEquals(1, part(ahead, at(0, 3.4, 0.3)), 1.0E-4);
    }

    @Test
    void whoIsNearAlreadyOnlyStopsWhatBringsItNearer() {
        AABB near = at(0, 1.2, 0.3);
        assertEquals(0, part(new Vec3(0, 0, 0.3), near));
        assertEquals(1, part(new Vec3(0, 0, -0.3), near));
        assertEquals(1, part(new Vec3(0.3, 0, 0), near));
        // Beside the way.
        assertEquals(1, part(new Vec3(0, 0, 0.3), at(1, 1, 0.3)));
    }
}
