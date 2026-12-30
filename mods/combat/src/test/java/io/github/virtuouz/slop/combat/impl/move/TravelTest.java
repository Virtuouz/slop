package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.engine.Course;
import io.github.virtuouz.slop.combat.impl.move.travel.Stride;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class TravelTest {
    private static final Stand ORIGIN = new Stand(Vec3.ZERO, 0, 0);
    private static final String DATA = "/data/slop_combat/slop_combat/";

    private static Run start(String name) throws IOException {
        var id = ResourceLocation.fromNamespaceAndPath("slop_combat", name);
        Graph graph = Trace.parse(Graph.CODEC, DATA + "graph/" + name + ".json");
        Plan plan =
                Plan.of(
                                id,
                                graph,
                                path -> {
                                    try {
                                        return Trace.parse(
                                                BladePath.CODEC,
                                                DATA + "path/" + path.getPath() + ".json");
                                    } catch (IOException e) {
                                        throw new AssertionError(e);
                                    }
                                })
                        .getOrThrow();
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
        for (long tick = (long) Math.ceil(run.start()) + 1; tick <= Math.ceil(run.end()); tick++) {
            int index = (int) tick - first;
            double distance = index >= 0 && index < distances.length ? distances[index] : 0;
            Vec3 actual = Stride.carries(run, tick) ? Travel.wanted(run, ORIGIN, tick) : Vec3.ZERO;
            assertEquals(
                    0, actual.distanceTo(new Vec3(0, 0, distance)), 1e-9, run.node() + " " + tick);
        }
    }

    private static final class Arena implements Course.Striker, Field {
        int hits;

        @Override
        public boolean able(Run run) {
            return true;
        }

        @Override
        public boolean strike(Run run, Graph.Blow blow, Contact contact) {
            hits++;
            return true;
        }

        @Override
        public List<Target> near(AABB box) {
            AABB victim = new AABB(-3, 0, -3, 3, 4, 3);
            return List.of(new Target(2, victim, victim));
        }

        @Override
        public boolean clear(Vec3 from, Vec3 to) {
            return true;
        }

        @Override
        public double eyes() {
            return 1.62;
        }
    }

    @Test
    void middleUsesTheRestOfTickSevenAndNeverRepaysDeniedTravel() throws IOException {
        for (double limit : new double[] {.6, .3, 0}) {
            Arena arena = new Arena();
            Course course = new Course(1, start("sword"));
            assertTrue(course.press(Graph.Input.LIGHT, Steering.NONE, 6));
            List<Footing> middle = new ArrayList<>();
            Stand before = ORIGIN;
            for (long tick = 7; tick <= 12; tick++) {
                Footing initial = new Footing(tick, before, before, true);
                course.tick(
                        initial,
                        arena,
                        arena,
                        (run, stand, from, to) -> {
                            Vec3 wanted = run.stepped(to).subtract(run.stepped(from));
                            double z = stand.feet().z + wanted.z;
                            if (initial.tick() < 10) z = Math.min(z, limit);
                            Footing path =
                                    new Footing(
                                            initial.tick(),
                                            stand,
                                            stand.at(new Vec3(0, 0, z)),
                                            true,
                                            from,
                                            to,
                                            wanted);
                            if (run.node().equals("middle")) middle.add(path);
                            return path;
                        });
                before = middle.getLast().to();
                if (tick == 7) {
                    assertEquals(6.4, middle.getFirst().begin(), 1e-9);
                    assertEquals(
                            .6, middle.stream().mapToDouble(p -> p.end() - p.begin()).sum(), 1e-9);
                    assertEquals(Math.min(.078, limit), before.feet().z, 1e-9);
                }
                if (tick == 8)
                    assertEquals(
                            .29,
                            middle.stream()
                                    .filter(p -> p.tick() == 8)
                                    .mapToDouble(p -> p.requested().z)
                                    .sum(),
                            1e-9);
                if (tick >= 9) assertEquals(limit, before.feet().z, 1e-9);
            }
            assertEquals(1, arena.hits);
        }
    }

    @Test
    void slideEndsOnlyTheBlockedComponentAtTheWall() {
        Stand end = new Stand(new Vec3(.25, 0, 1), 20, 0);
        var segments = new Footing(7, ORIGIN, end, true, 6.4, 7, new Vec3(1, 0, 1)).segments();
        assertEquals(2, segments.size());
        assertEquals(6.55, segments.getFirst().end(), 1e-9);
        assertEquals(5, segments.getFirst().to().yaw(), 1e-9);
        Footing moving = segments.getFirst();
        Footing sweep = moving.forSweep();
        assertEquals(0, moving.at(6.5).feet().distanceTo(sweep.at(6.5).feet()), 1e-9);
        assertEquals(moving.at(6.5).yaw(), sweep.at(6.5).yaw(), 1e-9);
        assertEquals(.25 / .15, sweep.to().feet().x - sweep.from().feet().x, 1e-9);
        Stand sliding = segments.getLast().at(6.7);
        assertEquals(.25, sliding.feet().x, 1e-9);
        assertEquals(.5, sliding.feet().z, 1e-9);
    }
}
