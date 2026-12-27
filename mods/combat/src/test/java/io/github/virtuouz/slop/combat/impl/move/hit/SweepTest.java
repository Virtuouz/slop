package io.github.virtuouz.slop.combat.impl.move.hit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.Track;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

/** The sweep against simply trying very many moments. The same cases every time. */
class SweepTest {
    private static final long SEED = 469;
    private static final int MOMENTS = 4000;

    private static Track track(Random random) {
        Quaternionf a = turn(random);
        Quaternionf b = new Quaternionf(a).rotateXYZ(turned(random), turned(random), 0);
        return new Track(List.of(key(0, random, a), key(0.4F, random, b), key(1, random, a)));
    }

    private static float turned(Random random) {
        return random.nextFloat() * 1.6F - 0.8F;
    }

    private static Quaternionf turn(Random random) {
        return new Quaternionf()
                .rotateYXZ(random.nextFloat() * 6, random.nextFloat() * 3, random.nextFloat() * 6);
    }

    private static Track.Key key(float tick, Random random, Quaternionf q) {
        return new Track.Key(
                tick,
                random.nextFloat() - 0.5F,
                random.nextFloat() + 0.5F,
                random.nextFloat(),
                q.x,
                q.y,
                q.z,
                q.w);
    }

    @Test
    void findsTheFirstTouchAndMissesNone() {
        Random random = new Random(SEED);
        ResourceLocation id = ResourceLocation.parse("test:random");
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
                        Optional.empty());
        Graph.Node node =
                new Graph.Node(
                        1,
                        id,
                        0,
                        Optional.empty(),
                        List.of(),
                        45,
                        Optional.empty(),
                        List.of(),
                        Map.of(),
                        List.of(),
                        Optional.empty(),
                        Optional.empty(),
                        List.of(blow));
        Graph graph =
                new Graph(
                        Optional.empty(),
                        List.of(new Graph.WayIn(Optional.empty(), "n", List.of())),
                        Map.of("edge", List.of(new Vec3(0, 0, 0.1), new Vec3(0.2, 0, 1.2))),
                        Map.of("n", node),
                        10);
        int touched = 0;
        for (int i = 0; i < 1000; i++) {
            BladePath path = new BladePath(Map.of("main", track(random)));
            Plan plan = Plan.of(id, graph, name -> path).getOrThrow();
            Run run =
                    Run.begin(1, plan, new Ask(id, 1, 1, 1, i % 2 == 0, Set.of(), Steering.NONE), 0)
                            .orElseThrow();
            Footing footing =
                    new Footing(
                            1,
                            new Stand(Vec3.ZERO, random.nextInt(360), random.nextInt(60) - 30),
                            new Stand(
                                    new Vec3(random.nextDouble() * 0.6, 0, 0),
                                    random.nextInt(360),
                                    random.nextInt(60) - 30),
                            true);
            AABB box =
                    new AABB(0, 0, 0, 0.3, 0.6, 0.3)
                            .move(
                                    random.nextDouble() * 2.6 - 1.3,
                                    random.nextDouble() * 1.6 + 0.2,
                                    random.nextDouble() * 2.6 - 1.3);
            Target target = new Target(5, box, box.move(random.nextDouble() - 0.5, 0, 0));
            Sweep.Touch touch = Sweep.first(run, blow, footing, 0, 1, target);
            double first = Double.NaN;
            double nearest = Double.POSITIVE_INFINITY;
            for (int k = 0; k <= MOMENTS && Double.isNaN(first); k++) {
                double time = (double) k / MOMENTS;
                List<Vec3> edge = run.edge(blow, footing.at(time), time);
                AABB there = target.at(time);
                double left = Math.sqrt(there.distanceToSqr(Sweep.closest(edge, there))) - 0.05;
                nearest = Math.min(nearest, left);
                if (left <= Sweep.NEAR) {
                    first = time;
                }
            }
            if (Double.isNaN(first)) {
                // Between two of the moments it may just have come near enough.
                assertTrue(touch == null || nearest < Sweep.NEAR + 0.005, "Case " + i);
            } else {
                touched++;
                assertTrue(touch != null, "Case " + i + " misses a touch at " + first);
                assertEquals(first, touch.time(), 0.03, "Case " + i);
            }
        }
        assertTrue(touched > 60, "Only " + touched + " touches prove little");
    }
}
