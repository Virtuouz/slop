package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class PlantedTest {
    private static final Path MOD = Path.of(System.getProperty("slop.combat.folder"));

    @Test
    void distantPivotLoadsAndReleasesWithoutMovingNearbyPlants() {
        var free = new Stance.Foot(new Vector3f(), new Vector3f(0, 0, -1));
        var far = free.moved(8, 0, 0);
        var close = free.moved(2, 0, 0);
        assertEquals(free.sole(), Drawing.Plant.pivot(free, far, 0).sole());
        assertEquals(4, Drawing.Plant.pivot(free, far, .375).sole().x, 1e-5);
        assertEquals(far.sole(), Drawing.Plant.pivot(free, far, 1).sole());
        assertEquals(close.sole(), Drawing.Plant.pivot(free, close, 0).sole());
    }

    @Test
    void sword() throws Exception {
        var baked =
                ClipCompiler.compile(
                        Files.readAllBytes(MOD.resolve("art/clips/slop_combat/sword.gltf")));
        var art =
                Support.ART
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        Files.readString(
                                                MOD.resolve("src/test/resources/planted.json"))))
                        .getOrThrow();
        var support =
                SupportBake.bake(art, Clip.read(baked.clip().orElseThrow().write()), baked.path());
        Files.writeString(MOD.resolve("build/planted.json"), ClipCompiler.json(support));
        var clip = baked.clip().orElseThrow();
        var graph =
                Graph.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        Files.readString(
                                                MOD.resolve(
                                                        "src/main/resources/data/slop_combat/slop_combat/graph/sword.json"))))
                        .getOrThrow();
        var profile =
                Profile.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        Files.readString(
                                                MOD.resolve(
                                                        "src/test/resources/planted-profile.json"))))
                        .getOrThrow();
        var id = ResourceLocation.parse("p2:sword");
        var plan =
                new Plan(
                        id,
                        graph,
                        Plan.of(id, graph, k -> baked.path()).getOrThrow().paths(),
                        profile);
        assertNull(new Profile.Source(graph, profile).problem());
        correction(plan, clip, support);
        var back =
                new Matrix4f()
                        .translation(0, 24, 0)
                        .scale(1, -1, -1)
                        .scale((float) (1 / Support.PIXEL));
        var trace =
                new StringBuilder(
                        "limit,tick,accepted,rightX,rightY,rightZ,leftX,leftY,leftZ,hipsY,gap\n");
        for (boolean mirror : new boolean[] {false, true}) {
            for (double limit : new double[] {.6, .3, 0}) {
                var right = new Drawing.Plant();
                var left = new Drawing.Plant();
                Vector3f first = null;
                for (double tick = 8; tick <= 21; tick += .125) {
                    var start = new Stand(new Vec3(12000000, 60, 12000000), 0, 0);
                    var step =
                            new Footing(
                                    1,
                                    start,
                                    start.at(start.feet().add(0, 0, limit)),
                                    true,
                                    0,
                                    1,
                                    new Vec3(0, 0, .6));
                    double fraction =
                            Math.clamp((support.art().root().at(tick).place().z - .7) / .6, 0, 1);
                    var segment =
                            step.segments().stream()
                                    .filter(part -> fraction <= part.end())
                                    .findFirst()
                                    .orElseThrow();
                    Stand stand = segment.at(fraction);
                    var origin = stand.feet();
                    double moved = origin.z - start.feet().z;
                    assertEquals(Math.min(limit, fraction * .6), moved, 1e-6);
                    var body = Drawing.body(clip, plan, "middle", tick, mirror);
                    var shift = Drawing.place(support, clip, tick, mirror);
                    var pose =
                            body.on(
                                            new Vector3f(body.hips()).add(shift),
                                            body.pelvis(),
                                            body.head())
                                    .feet(
                                            right.place(
                                                    support,
                                                    "right",
                                                    tick,
                                                    mirror,
                                                    stand,
                                                    origin,
                                                    back,
                                                    p -> true,
                                                    body.mainFoot()),
                                            left.place(
                                                    support,
                                                    "left",
                                                    tick,
                                                    mirror,
                                                    stand,
                                                    origin,
                                                    back,
                                                    p -> true,
                                                    body.otherFoot()));
                    int side = mirror ? -1 : 1;
                    var solved = pose.solve(side, false, false, right.edge(), left.edge());
                    right.solved(solved.mainLeg());
                    left.solved(solved.otherLeg());
                    float gap = Skeleton.fist(solved.main(), -side).distance(pose.main().fist());
                    var toe =
                            solved.mainLeg()
                                    .point(new Vector3f(0, 12, -2))
                                    .sub(0, 0, (float) (moved / Support.PIXEL));
                    var other =
                            solved.otherLeg()
                                    .point(new Vector3f(0, 12, -2))
                                    .sub(0, 0, (float) (moved / Support.PIXEL));
                    if (first == null) first = toe;
                    String where = limit + " at " + tick + " mirrored " + mirror;
                    assertEquals(-2, right.edge());
                    assertEquals(0, first.distance(toe), 1, where);
                    assertEquals(0, gap, 1, where);
                    if (left.edge() != 0) assertEquals(24, other.y, 1, where);
                    if (!mirror)
                        trace.append(
                                limit
                                        + ","
                                        + tick
                                        + ","
                                        + moved
                                        + ","
                                        + toe.x
                                        + ","
                                        + toe.y
                                        + ","
                                        + toe.z
                                        + ","
                                        + other.x
                                        + ","
                                        + other.y
                                        + ","
                                        + other.z
                                        + ","
                                        + solved.hips().y
                                        + ","
                                        + gap
                                        + "\n");
                    if (tick == 12) {
                        var rest = right.keep(origin, back, p -> true, body.mainFoot());
                        assertEquals(pose.mainFoot().sole(), rest.sole());
                        for (float swing : new float[] {-5, 5}) {
                            var stride = body.mainFoot().moved(0, -3, swing);
                            assertEquals(
                                    rest.sole(),
                                    right.keep(origin, back, p -> true, stride).sole());
                        }
                        assertEquals(-2, right.edge());
                    }
                    if (tick == 21) {
                        assertEquals(
                                body.mainFoot(),
                                right.place(
                                        support,
                                        "right",
                                        tick,
                                        mirror,
                                        stand,
                                        origin,
                                        back,
                                        p -> false,
                                        body.mainFoot()));
                        assertEquals(0, right.edge());
                    }
                }
            }
        }
        Files.writeString(MOD.resolve("build/planted.csv"), trace);
    }

    private static void correction(Plan plan, Clip clip, Support support) {
        var draw = new DrawingTest.Drawn(plan.id(), plan, clip);
        var middle = draw.run("middle", false);
        var playing = new Playing();
        playing.tick(0, middle, false);
        var before = playing.at(4);
        var corrected = middle.linked(plan, middle.ask(), "middle", 1, 8, false);
        playing.tick(5, corrected, false);
        var after = playing.at(4.25);
        assertTrue(after.tick() < before.tick());
        assertEquals(before.change() + 1, after.change());
        assertEquals(0, after.mended());
        var stand = new Stand(new Vec3(0, 0, .3), 0, 0);
        var seen = new Seen(corrected, stand, 4);
        var stale = Drawing.body(clip, plan, "middle", before.tick(), false);
        var expected = Drawing.body(clip, plan, "middle", after.tick(), false);
        // A low outgoing catch and an already moving pickup cannot add their travel twice.
        var pickup = Drawing.body(clip, plan, "middle", 8, false);
        var halfway = expected.caught(stale, pickup, .5F);
        var centre = new Vector3f(stale.main().fist()).lerp(expected.main().fist(), .5F);
        assertEquals(0, centre.distance(halfway.main().fist()), .001);
        var back =
                new Matrix4f()
                        .translation(0, 24, 0)
                        .scale(1, -1, -1)
                        .scale((float) (1 / Support.PIXEL));
        var hand =
                Drawing.place(
                        seen,
                        after,
                        4.25,
                        support.art().sockets().get(Graph.Side.MAIN),
                        stale.main(),
                        stand.feet(),
                        back);
        assertEquals(0, hand.fist().distance(expected.main().fist()), .001);
        assertEquals(0, hand.blade().distance(expected.main().blade()), .001);
        assertEquals(stale.main().elbow(), hand.elbow());
        assertTrue(playing.at(5).mended() > 0);
    }

    @Test
    void bothHandsFollowOneCorrectedShaft() throws Exception {
        var baked =
                ClipCompiler.compile(
                        Files.readAllBytes(
                                MOD.resolve("src/test/resources/support/trial/hold.gltf")));
        var clip = baked.clip().orElseThrow();
        var sockets = baked.support().orElseThrow().art().sockets();
        var id = ResourceLocation.parse("trial:hold");
        var graph =
                Graph.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        """
                                        {"ways":[{"to":"hold"}],"nodes":{"hold":{"ticks":1,"clip":"trial:hold","blows":[]}}}
                                        """))
                        .getOrThrow();
        var plan = Plan.of(id, graph, k -> baked.path()).getOrThrow();
        var draw = new DrawingTest.Drawn(id, plan, clip);
        var back =
                new Matrix4f()
                        .translation(0, 24, 0)
                        .scale(1, -1, -1)
                        .scale((float) (1 / Support.PIXEL));
        for (boolean mirror : new boolean[] {false, true}) {
            var run = draw.run("hold", mirror);
            var now = new Playing.Now(Playing.Kind.RUNS, run, .5, 1, 1, 0);
            var stale = Drawing.body(clip, plan, "hold", 0, mirror);
            for (double room : new double[] {.6, .3, 0}) {
                var stand = new Stand(new Vec3(10000000, 64, 10000000 + room), 0, 0);
                var seen = new Seen(run, stand, 0);
                Vec3 origin = stand.feet().add(0, 0, (.6 - room) / 4);
                var main =
                        Drawing.place(
                                seen,
                                now,
                                .5,
                                sockets.get(Graph.Side.MAIN),
                                stale.main(),
                                origin,
                                back);
                var off =
                        Drawing.place(
                                seen,
                                now,
                                .5,
                                sockets.get(Graph.Side.OFF),
                                stale.other(),
                                origin,
                                back);
                assertEquals(12, main.fist().distance(off.fist()), .01);
                assertEquals(
                        (origin.z - run.world("main", Vec3.ZERO, stand, .5).z) / Support.PIXEL,
                        main.fist().z,
                        .001);
                var solved = stale.hands(main, off).solve(mirror ? -1 : 1, false, true);
                assertEquals(
                        0, Skeleton.fist(solved.main(), mirror ? 1 : -1).distance(main.fist()), 1);
                assertEquals(
                        0, Skeleton.fist(solved.other(), mirror ? -1 : 1).distance(off.fist()), 1);
            }
        }
    }
}
