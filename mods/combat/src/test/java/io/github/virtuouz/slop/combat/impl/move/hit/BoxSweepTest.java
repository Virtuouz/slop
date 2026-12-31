package io.github.virtuouz.slop.combat.impl.move.hit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Target;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class BoxSweepTest {
    private static final Stand START = new Stand(Vec3.ZERO, 0, 0);
    private static final String PARTS =
            """
            [
              {"min":[-0.02,0.3,1.4],"max":[0.02,0.7,1.6]},
              {"min":[-0.02,-0.7,1.4],"max":[0.02,-0.3,1.6],"power":0.8,
               "slam":{"radius":2,"height":0.4,"power":0.5}},
              {"min":[-0.01,-0.01,0],"max":[0.01,0.01,1.4],"power":0.25}
            ]
            """;
    private static final String SLIDE =
            """
            [[0,0,1,0,0,0,0,1],[1,0,1,0,0,0,0,1]]
            """;

    private static Run run(String keys, boolean mirrored, double scale) throws IOException {
        var file =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/gametest/resources/data/slop_combat_test/slop_combat/profile/exits.json");
        var json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        json.getAsJsonObject("rules")
                .getAsJsonObject("nodes")
                .getAsJsonObject("wrath")
                .getAsJsonObject("blows")
                .getAsJsonObject("wrath0")
                .add("volumes", JsonParser.parseString(PARTS));
        var profile = Profile.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        var graph =
                Graph.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        """
                                        {"ways":[{"to":"wrath"}],"edges":{"head":[[0,-0.5,1.5],[0,0.5,1.5]]},
                                         "nodes":{"wrath":{"ticks":1,"clip":"test:hammer","blows":[
                                           {"id":"wrath0","at":[0,1],"track":"main","edge":"head","radius":0.1,"damage":1}]}}}
                                        """))
                        .getOrThrow();
        var path =
                BladePath.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString("{\"tracks\":{\"main\":" + keys + "}}"))
                        .getOrThrow();
        var id = ResourceLocation.parse("test:hammer");
        var plan = new Plan(id, graph, Map.of("wrath", path), profile);
        return Run.begin(
                        1,
                        plan,
                        new Ask(id, 1.6, scale, 1, mirrored, Set.of(), Steering.NONE),
                        0,
                        r -> true)
                .orElseThrow();
    }

    private record Scene(List<Target> targets, List<AABB> walls) implements Sweep.Collision {
        public List<Target> near(AABB bounds) {
            return targets.stream()
                    .filter(t -> bounds.intersects(t.from().minmax(t.to())))
                    .toList();
        }

        public List<AABB> blocks(AABB bounds) {
            return walls;
        }

        public List<Vec3> solid(Run run, Graph.Blow blow) {
            throw new AssertionError();
        }

        public boolean clear(Vec3 from, Vec3 to) {
            return walls.stream().noneMatch(b -> b.clip(from, to).isPresent());
        }

        public double eyes() {
            return 1.62;
        }
    }

    private static Target pin(int id, double x, double y, double z) {
        var p = new Vec3(x, y, z);
        var box = new AABB(p, p).inflate(.0001);
        return new Target(id, box, box);
    }

    private static Sweep.Result sweep(Run run, Vec3 shift, List<Target> targets, AABB... walls) {
        return Sweep.trace(
                1,
                run,
                run.part().blows().getFirst(),
                new Footing(1, START, START.at(shift), true),
                0,
                1,
                new Scene(targets, List.of(walls)),
                i -> true,
                true);
    }

    @Test
    void facesAndHaftCrossThinTargetsBetweenSamples() throws IOException {
        var run = run(SLIDE, false, 1);
        for (double speed : new double[] {.46153846, .75, 2.5, 12, 250}) {
            double x = speed * .413;
            var hits =
                    sweep(
                                    run,
                                    new Vec3(speed, 0, 0),
                                    List.of(
                                            pin(2, x, 1.6, 1.5),
                                            pin(3, x, .4, 1.5),
                                            pin(4, x, 1, .6),
                                            pin(5, x, 1, 1.5)))
                            .contacts();
            assertEquals(List.of(1., .8, .25), hits.stream().map(Contact::power).toList());
            assertEquals((x - .0201) / speed, hits.getFirst().time(), 1e-6);
        }
        var budget = new Profile.Budget(4, 8, 1, 1, 1, 1, 1);
        var share = new Profile.Budget(1, 1, 1, 1, 1, 1, 1);
        var ledger = new ActionCredit(budget);
        assertEquals(1, ledger.take(2, budget, share, .25).damage());
        assertEquals(3, ledger.take(2, budget, share, 1).damage());
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    // The accepted segments of the 12-block vault, with a 15-tick hang at five.
    private static Vec3 vault(int tick) {
        double lift =
                tick < 4
                        ? 0
                        : tick < 14
                                ? 5 * smooth((tick - 4) / 10.)
                                : tick <= 29 ? 5 : 5 * (1 - smooth((tick - 29) / 10.));
        return new Vec3(0, lift, 12 * smooth(tick / 39.));
    }

    @Test
    void movingPinCrossesDuringAscentHangAndDescent() throws IOException {
        var run = run(SLIDE, false, 1);
        for (int tick = 0; tick < 39; tick++) {
            Vec3 start = vault(tick);
            Vec3 end = vault(tick + 1);
            Vec3 mid = start.lerp(end, .413).add(0, 1.5, 1.5);
            AABB pin = new AABB(mid, mid).inflate(.0001);
            Target crossing = new Target(2, pin.move(-.413, 0, 0), pin.move(.587, 0, 0));
            var scene = new Scene(List.of(crossing), List.of());
            var feet = new Footing(1, START.at(start), START.at(end), true);
            var hit =
                    Sweep.find(1, run, run.part().blows().getFirst(), feet, 0, 1, scene, i -> true)
                            .getFirst();
            assertEquals(.3929, hit.time(), .000002);
        }
    }

    @Test
    void rotatingCornerTravelsOutsideTheChord() throws IOException {
        for (boolean mirror : new boolean[] {true, false}) {
            var run =
                    run(
                            """
                            [[0,0,1,0,0,0,0,1],[1,0,1,0,0,0.8660254,0,0.5]]
                            """,
                            mirror,
                            2);
            Vec3 p = run.world("main", new Vec3(.039, 1.39, 3.19), START, .367);
            var hits =
                    sweep(run, Vec3.ZERO, List.of(pin(2, p.x, p.y, p.z), pin(3, 0, 2, 1)))
                            .contacts();
            assertEquals(1, hits.size());
            assertEquals(2, hits.getFirst().victim());
            assertTrue(hits.getFirst().time() > .3 && hits.getFirst().time() <= .367);
        }
    }

    @Test
    void slamNeedsGroundAndPaysEachTargetOnce() throws IOException {
        var run = run(SLIDE, false, 1);
        var down = new Vec3(0, -2.5, 0);
        var targets =
                List.of(
                        pin(2, 0, .2, 1.5),
                        pin(3, 1.7, .2, 1.5),
                        pin(4, 1.7, .6, 1.5),
                        pin(5, 1.7, .2, 3.2));
        var floor = new AABB(-4, -1, -4, 4, 0, 4);
        var result = sweep(run, down, targets, floor);
        assertTrue(result.splashes());
        assertEquals(.12, result.stop(), 1e-6);
        assertEquals(List.of(.8, .5), result.contacts().stream().map(Contact::power).toList());
        assertEquals(3, result.contacts().getLast().victim());
        assertEquals(result.stop(), result.contacts().getLast().time());
        assertFalse(sweep(run, down, targets).splashes());
        assertEquals(
                1,
                sweep(run, down, targets, floor, new AABB(.5, 0, 1, .6, 1, 2)).contacts().size());
        var wall =
                sweep(
                        run,
                        new Vec3(12, 0, 0),
                        List.of(pin(6, 7, 1.6, 1.5)),
                        new AABB(2, 0, 0, 2.01, 3, 2));
        assertTrue(wall.contacts().isEmpty());
        assertFalse(wall.splashes());
    }
}
