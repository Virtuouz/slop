package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import io.github.virtuouz.slop.combat.impl.move.travel.Stride;
import java.io.IOException;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class TravelTest {
    private static final Stand ORIGIN = new Stand(Vec3.ZERO, 0, 0);
    private static final String DATA = "/data/slop_combat/slop_combat/";

    private static Run start(String name) throws IOException {
        var id = ResourceLocation.fromNamespaceAndPath("slop_combat", name);
        Graph graph = Trace.parse(Graph.CODEC, DATA + "graph/" + name + ".json");
        Plan plan = Plan.of(id, graph, path -> {
            try {
                return Trace.parse(BladePath.CODEC, DATA + "path/" + path.getPath() + ".json");
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        }).getOrThrow();
        Ask ask = new Ask(id, 2, 1, 1, false, Set.of(Graph.From.GROUND), Steering.NONE);
        return Run.begin(1, plan, ask, 0, leap -> true).orElseThrow();
    }

    @Test
    void legacyStepsAtSpeedTwo() throws IOException {
        Run wrath = start("sword");
        Run middle = wrath.linked("middle", Steering.NONE, wrath.end());
        Run high = middle.linked("high", Steering.NONE, middle.end());
        legacy(wrath, 1, .238, .33, .132);
        // Tick 7 was wrath's. Middle takes its first two file ticks together.
        legacy(middle, 8, .368, .232);
        legacy(high, 21, .312, .42, .168);
        legacy(start("sword_heavy"), 1, .298, .43, .172);
        double glide = 2.9 / 4.4;
        legacy(start("passing_cut"), 4, .3, glide, glide, glide, glide, .4 * glide);
    }

    private static void legacy(Run run, int first, double... distances) {
        for (long tick = (long)Math.ceil(run.start()) + 1; tick <= Math.ceil(run.end()); tick++) {
            int index = (int)tick - first;
            double distance = index >= 0 && index < distances.length ? distances[index] : 0;
            Vec3 actual = Stride.carries(run, tick) ? Travel.wanted(run, ORIGIN, tick) : Vec3.ZERO;
            assertEquals(0, actual.distanceTo(new Vec3(0, 0, distance)), 1e-9, run.node() + " " + tick);
        }
    }
}
