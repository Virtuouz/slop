package io.github.virtuouz.slop.combat.impl.move.hit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Swept;
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.engine.Course;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SweepTrialTest {
    private static final Stand FEET = new Stand(Vec3.ZERO, 0, 0);
    private static final Footing FOUR = new Footing(4, FEET, FEET, true);
    private final Run run;
    private final Graph.Blow blow;

    private static <T> T read(String file, Codec<T> codec) throws IOException {
        Path path = Path.of(System.getProperty("slop.combat.folder"), "src", file);
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(path)))
                .getOrThrow();
    }

    SweepTrialTest() throws IOException {
        // Replay E4's steel and motion with the trial's blow names and reservation rules.
        String trial = "gametest/resources/data/slop_combat_test/slop_combat/";
        var exits = read(trial + "graph/exits.json", Graph.CODEC);
        var steel =
                read("main/resources/data/slop_combat/slop_combat/graph/sword.json", Graph.CODEC);
        var graph =
                new Graph(
                        exits.clock(),
                        exits.ways(),
                        Map.of("edge", steel.edges().get("blade")),
                        exits.nodes(),
                        exits.shoulders(),
                        exits.keep());
        var profile = read(trial + "profile/exits.json", Profile.CODEC);
        var sword =
                read(
                        "main/resources/data/slop_combat/slop_combat/path/sword.json",
                        BladePath.CODEC);
        var id = ResourceLocation.parse("slop_combat_test:exits");
        var plan = new Plan(id, graph, Map.of("wrath", sword), profile);
        var ask = new Ask(id, 1.6, 1.2, 1, false, Set.of(), Steering.NONE);
        run = Run.begin(1, plan, ask, 0, r -> true).orElseThrow();
        blow = run.part().blows().getFirst();
    }

    @Test
    void deniedFirstPartStillReservesTheOwner() {
        class Parts implements Field, Course.Striker {
            final List<Integer> attempts = new ArrayList<>();

            public List<Target> near(AABB bounds) {
                List<Target> targets = new ArrayList<>();
                var box = new AABB(-3, 0, -3, 3, 3, 3);
                for (int i = 18; i >= 2; i--) targets.add(new Target(i, box, box));
                return targets;
            }

            public int owner(int id) {
                return id == 18 ? 21 : 20;
            }

            public boolean clear(Vec3 a, Vec3 b) {
                return true;
            }

            public double eyes() {
                return 1.62;
            }

            public boolean able(Run active) {
                return true;
            }

            public boolean strike(Run active, Graph.Blow stroke, Contact contact) {
                attempts.add(contact.victim());
                return false;
            }
        }
        Parts parts = new Parts();
        var course = new Course(1, run);
        for (int i = 1; i <= 5; i++) course.tick(new Footing(i, FEET, FEET, true), parts, parts);
        assertEquals(List.of(2, 18), parts.attempts);
    }

    private record Scene(Target target, List<AABB> blocks) implements Sweep.Collision {
        public List<Target> near(AABB bounds) {
            return List.of(target);
        }

        public double eyes() {
            return 1.62;
        }

        public boolean clear(Vec3 from, Vec3 to) {
            return blocks.stream()
                    .noneMatch(box -> box.contains(from) || box.clip(from, to).isPresent());
        }

        public List<Vec3> solid(Run run, Graph.Blow blow) {
            return List.of(Vec3.ZERO, new Vec3(0, 0, .9 * run.ask().mainLength()));
        }

        public List<AABB> blocks(AABB bounds) {
            return blocks.stream().filter(bounds::intersects).toList();
        }
    }

    private Sweep.Result trace(Target target, AABB... blocks) {
        return Sweep.trace(
                1,
                run,
                blow,
                FOUR,
                run.time(blow.at().first()),
                4,
                new Scene(target, List.of(blocks)),
                id -> true);
    }

    @Test
    void cornerShutsTheStrokeWithAClearEyeRay() {
        Vec3 tip = new Vec3(-.277, .894, 1.638);
        AABB small = new AABB(tip, tip).inflate(.01);
        Target target = new Target(2, small, small);
        AABB corner = new AABB(-1.2, -.18, .9, -.2, .82, 1.9);
        Contact open = trace(target).contacts().getFirst();
        assertTrue(new Scene(target, List.of(corner)).clear(new Vec3(0, 1.62, 0), open.place()));
        var blocked = trace(target, corner);
        assertTrue(blocked.stop() < open.time());
        assertTrue(blocked.contacts().isEmpty());
        assertTrue(trace(target, new AABB(-1, 0, .5, 1, 2, 1.5)).contacts().isEmpty());

        var course = new Course(1, run);
        var ground = new ArrayList<Sweep.BlockTouch>();
        Course.Striker striker =
                new Course.Striker() {
                    public boolean able(Run current) {
                        return true;
                    }

                    @Override
                    public void ground(
                            Run current, String name, Graph.Side side, Sweep.BlockTouch hit) {
                        ground.add(hit);
                    }

                    public boolean strike(Run current, Graph.Blow b, Contact c) {
                        throw new AssertionError(c);
                    }
                };
        course.tick(FOUR, new Scene(target, List.of(corner)), striker);
        var next = new Footing(5, FEET, FEET, true);
        assertEquals(
                1,
                Sweep.find(1, run, blow, next, 4, 5, new Scene(target, List.of()), id -> true)
                        .size());
        course.tick(next, new Scene(target, List.of()), striker);
        assertEquals(1, ground.size());
        assertEquals(blocked.stop(), ground.getFirst().time());
        assertEquals(0, corner.distanceToSqr(ground.getFirst().place()), 1e-12);
        assertTrue(ground.getFirst().speed() > 0);
    }

    @Test
    void thinCrossingAndAnEarlierHitSurviveALaterWall() {
        Vec3 tip = run.edge(blow, FEET, 3.6).getLast();
        AABB small = new AABB(tip, tip).inflate(.01);
        Target crossing = new Target(2, small.move(-.6, 0, 0), small.move(.4, 0, 0));
        Vec3 end = run.world(blow.track(), new Vec3(0, 0, 1.08), FEET, 3.98);
        var result = trace(crossing, new AABB(end, end).inflate(.01));
        double hit = result.contacts().getFirst().time();
        assertTrue(hit > 3.2 && hit < 3.6 && hit < result.stop() && result.stop() < 4);
    }

    @Test
    void tiltedAndMirroredSteelStillMeetsAThinMovingBox() {
        for (boolean mirror : new boolean[] {false, true}) {
            for (int pitch : new int[] {-85, 85}) {
                var ask = new Ask(run.plan().id(), 1.6, 1, 1, mirror, Set.of(), Steering.NONE);
                var swing = Run.begin(2, run.plan(), ask, 0, r -> true).orElseThrow();
                var stand = new Stand(Vec3.ZERO, 0, pitch);
                var feet = new Footing(4, stand, stand, true);
                Vec3 tip = swing.edge(blow, stand, 3.6).getLast();
                AABB small = new AABB(tip, tip).inflate(.01);
                double side = mirror ? -1 : 1;
                Target crossing =
                        new Target(2, small.move(-.6 * side, 0, 0), small.move(.4 * side, 0, 0));
                var hit =
                        Sweep.find(
                                        1,
                                        swing,
                                        blow,
                                        feet,
                                        swing.time(blow.at().first()),
                                        4,
                                        new Scene(crossing, List.of()),
                                        id -> true)
                                .getFirst();
                assertTrue(hit.time() > 3.2 && hit.time() < 3.6);
                assertEquals(0, crossing.at(hit.time() - 3).distanceToSqr(hit.place()), 1e-12);
            }
        }
    }

    @Test
    void aGripOnlyBrushWinsAtTheOpeningInstant() {
        double first = run.time(blow.at().first());
        var grip = run.world(blow.track(), Vec3.ZERO, FEET, first);
        var corner = new AABB(grip, grip).inflate(.005);
        var tip = run.edge(blow, FEET, first).getLast();
        var box = new AABB(tip, tip).inflate(.01);
        var target = new Target(2, box, box);
        assertEquals(first, trace(target).contacts().getFirst().time());
        assertTrue(
                Sweep.first(run, blow, FOUR, first, first + .001, new Target(3, corner, corner))
                        == null);
        var result = trace(target, corner);
        assertEquals(first, result.stop());
        assertTrue(result.contacts().isEmpty());
    }

    @Test
    void oldContactWinsAtTheSameDueTime() {
        var order = new Late.Order();
        List<String> seen = new ArrayList<>();
        var way = new Swept(run, blow, FOUR, 3.2, 4);
        order.add(way, 1, 16.5, 0, 2, 2, true, () -> seen.add("live"));
        order.add(way, 7, 13.5, 3, 4, 6, true, () -> seen.add("second part"));
        order.add(way, 7, 13.5, 3, 4, 5, true, () -> seen.add("first part"));
        order.add(way, 9, 13.5, 3, 0, 0, false, () -> seen.add("wall"));
        order.add(way, 3, 13.5, 3, 9, 9, true, () -> seen.add("first actor"));
        order.before(16.5);
        assertTrue(seen.isEmpty());
        order.before(17);
        assertEquals(List.of("wall", "first actor", "first part", "second part", "live"), seen);
    }
}
