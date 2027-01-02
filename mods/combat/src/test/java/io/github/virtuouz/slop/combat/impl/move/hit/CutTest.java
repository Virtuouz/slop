package io.github.virtuouz.slop.combat.impl.move.hit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Impacts;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Track;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The way of a hit is that of the blade. The blade points ahead, to z. */
class CutTest {
    private static final ResourceLocation ID = ResourceLocation.parse("test:cut");

    /** A blade that goes from one place to another in a tick, held by a body that looks so. */
    private static Impacts.Aim aim(Vec3 from, Vec3 to, Vec3 step, float yaw, boolean mirrored) {
        return aim(from, to, step, yaw, mirrored, Optional.empty());
    }

    private static Impacts.Aim aim(
            Vec3 from, Vec3 to, Vec3 step, float yaw, boolean mirrored, Optional<Vec3> direction) {
        Graph.Blow blow =
                new Graph.Blow(
                        "a",
                        new Graph.Span(0, 1),
                        "main",
                        "edge",
                        0.05,
                        1,
                        0,
                        false,
                        Optional.empty(),
                        Optional.empty(),
                        new Graph.Impact(Optional.empty(), direction, 1, Optional.empty()),
                        Optional.empty());
        List<Graph.Place> steps = List.of(new Graph.Place(0, Vec3.ZERO), new Graph.Place(1, step));
        Graph.Node node =
                new Graph.Node(
                        1,
                        ID,
                        0,
                        Optional.empty(),
                        List.of(),
                        45,
                        Optional.empty(),
                        steps,
                        Map.of(),
                        List.of(),
                        Optional.empty(),
                        Optional.empty(),
                        List.of(blow),
                        Optional.empty());
        Graph graph =
                new Graph(
                        Optional.empty(),
                        List.of(new Graph.WayIn(Optional.empty(), "n", List.of())),
                        Map.of("edge", List.of(new Vec3(0, 0, 0.1), new Vec3(0, 0, 1.5))),
                        Map.of("n", node),
                        Graph.SHOULDERS,
                        10);
        Track track = new Track(List.of(key(0, from), key(1, to)));
        Plan plan = Plan.of(ID, graph, name -> new BladePath(Map.of("main", track))).getOrThrow();
        Run run =
                Run.begin(
                                1,
                                plan,
                                new Ask(ID, 1, 1, 1, mirrored, Set.of(), Steering.NONE),
                                0,
                                leap -> true)
                        .orElseThrow();
        Stand stand = new Stand(new Vec3(7, 0, 7), yaw, 0);
        Vec3 place = run.edge(blow, stand, 0.5).getLast();
        return Cut.aim(run, blow, stand, 0.5, place, false);
    }

    private static Track.Key key(float tick, Vec3 at) {
        return new Track.Key(tick, (float) at.x, (float) at.y, (float) at.z, 0, 0, 0, 1);
    }

    private static void expect(double x, double z, double tilt, Impacts.Aim aim) {
        double flat = Math.cos(Math.asin(tilt));
        assertEquals(tilt, aim.tilt(), 0.01);
        if (flat > 0.01) {
            assertEquals(x / flat, -Math.sin(aim.angle()), 0.01);
            assertEquals(z / flat, Math.cos(aim.angle()), 0.01);
        }
    }

    @Test
    void theReactionFollowsTheAuthoredPushIncludingMirroring() {
        var left = Optional.of(new Vec3(2, 0, 0));
        expect(1, 0, 0, aim(Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, 0, false, left));
        expect(0, 1, 0, aim(Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, 90, false, left));
        expect(-1, 0, 0, aim(Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, 0, true, left));
        expect(
                0,
                0,
                1,
                aim(Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, 90, false, Optional.of(new Vec3(0, -1, 0))));
    }

    @Test
    void goesTheWayOfTheBladeAndTurnsWithTheBody() {
        Vec3 right = new Vec3(-0.5, 1.2, 0.3);
        Vec3 left = new Vec3(0.5, 1.2, 0.3);
        expect(1, 0, 0, aim(right, left, Vec3.ZERO, 0, false));
        expect(-1, 0, 0, aim(left, right, Vec3.ZERO, 0, false));
        expect(-1, 0, 0, aim(right, left, Vec3.ZERO, 0, true));
        // Looking west, left is south.
        expect(0, 1, 0, aim(right, left, Vec3.ZERO, 90, false));
    }

    @Test
    void knowsAChopFromARisingCutAndAThrust() {
        Vec3 high = new Vec3(0, 1.8, 0.3);
        Vec3 low = new Vec3(0, 0.8, 0.3);
        assertTrue(aim(high, low, Vec3.ZERO, 0, false).tilt() > 0.99);
        assertTrue(aim(low, high, Vec3.ZERO, 0, false).tilt() < -0.99);
        expect(0, 1, 0, aim(new Vec3(0, 1, 0), new Vec3(0, 1, 0.6), Vec3.ZERO, 0, false));
    }

    @Test
    void aBladeHeldStillGoesWithTheStepOrAhead() {
        Vec3 still = new Vec3(0, 1, 0.3);
        expect(-1, 0, 0, aim(still, still, new Vec3(0, 0, 1), 90, false));
        expect(-1, 0, 0, aim(still, still, Vec3.ZERO, 90, false));
    }
}
