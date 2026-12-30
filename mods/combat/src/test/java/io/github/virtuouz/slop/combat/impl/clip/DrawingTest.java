package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.OwnHold;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Every drawn move in the mod, looked at all the way through: does a body really hold it? */
class DrawingTest {
    private static final Path MOD = Path.of(System.getProperty("slop.combat.folder"));
    // A pixel of the player's model, in blocks.
    private static final double PIXEL = 0.9375 / 16;
    // docs/combat-bar.md: 28 degrees and a little for an arm that has no wrist.
    private static final double WRIST = 45;
    private static final double OWN_WRIST = 28.1;

    record Drawn(ResourceLocation id, Plan plan, Clip clip) {
        Run run(String node, boolean mirrored) {
            Ask ask = new Ask(id, 1.6, 1, 1, mirrored, Set.of(), Steering.NONE);
            return Run.at(
                    1,
                    plan,
                    ask,
                    node,
                    -1,
                    io.github.virtuouz.slop.combat.api.StepWay.NONE,
                    0,
                    0,
                    0,
                    false);
        }
    }

    /** All graphs of this mod and its game tests whose clip has a body. */
    static List<Drawn> all() {
        List<Drawn> all = new ArrayList<>();
        for (String root : new String[] {"src/main/resources", "src/gametest/resources"}) {
            Path resources = MOD.resolve(root);
            for (Path file : files(resources.resolve("data"), "/slop_combat/graph/")) {
                String pack = resources.resolve("data").relativize(file).getName(0).toString();
                String name =
                        resources
                                .resolve("data")
                                .resolve(pack)
                                .resolve("slop_combat/graph")
                                .relativize(file)
                                .toString()
                                .replace('\\', '/')
                                .replace(".json", "");
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(pack, name);
                Graph graph = Graph.CODEC.parse(JsonOps.INSTANCE, json(file)).result().orElse(null);
                Plan plan =
                        graph == null
                                ? null
                                : Plan.of(id, graph, path -> path(resources, path))
                                        .result()
                                        .orElse(null);
                if (plan == null) {
                    // The game tests have two with mistakes, on purpose.
                    assertTrue(Set.of("broken", "pathless").contains(name), id + " has a mistake");
                    continue;
                }
                for (var clip :
                        graph.nodes().values().stream().map(Graph.Node::clip).distinct().toList()) {
                    Path body =
                            resources.resolve(
                                    "assets/"
                                            + clip.getNamespace()
                                            + "/slop_combat/clip/"
                                            + clip.getPath()
                                            + ".clip");
                    if (!Files.exists(body)) {
                        assertTrue(
                                !Files.exists(
                                                resources.resolve(
                                                        "data/"
                                                                + pack
                                                                + "/slop_combat/profile/"
                                                                + name
                                                                + ".json"))
                                        || io.github.virtuouz.slop.combat.impl.move.Profile.CODEC
                                                        .parse(
                                                                JsonOps.INSTANCE,
                                                                json(
                                                                        resources.resolve(
                                                                                "data/"
                                                                                        + pack
                                                                                        + "/slop_combat/profile/"
                                                                                        + name
                                                                                        + ".json")))
                                                        .getOrThrow()
                                                        .version()
                                                == 1,
                                id + " missing clip " + clip);
                        continue;
                    }
                    var nodes = new java.util.HashMap<>(graph.nodes());
                    nodes.values().removeIf(node -> !node.clip().equals(clip));
                    var subset =
                            new Graph(
                                    graph.clock(),
                                    graph.ways(),
                                    graph.edges(),
                                    nodes,
                                    graph.shoulders(),
                                    graph.keep());
                    try {
                        all.add(
                                new Drawn(
                                        id,
                                        new Plan(id, subset, plan.paths()),
                                        Clip.read(Files.readAllBytes(body))));
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                }
            }
        }
        assertTrue(!all.isEmpty(), "No drawn move found");
        return all;
    }

    private static List<Path> files(Path root, String with) {
        if (!Files.exists(root)) {
            return List.of();
        }
        try (Stream<Path> found = Files.walk(root)) {
            return found.filter(path -> path.toString().replace('\\', '/').contains(with))
                    .filter(path -> path.toString().endsWith(".json"))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static com.google.gson.JsonElement json(Path file) {
        try {
            return JsonParser.parseString(Files.readString(file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static BladePath path(Path resources, ResourceLocation id) {
        Path file =
                resources.resolve(
                        "data/"
                                + id.getNamespace()
                                + "/slop_combat/path/"
                                + id.getPath()
                                + ".json");
        return Files.exists(file)
                ? BladePath.CODEC.parse(JsonOps.INSTANCE, json(file)).result().orElse(null)
                : null;
    }

    /** As the model counts, back to blocks from the feet: x to the left, y up, z forward. */
    private static Vec3 blocks(Vector3f p) {
        return new Vec3(p.x * PIXEL, (24 - p.y) * PIXEL, -p.z * PIXEL);
    }

    private interface Look {
        void at(Drawn move, String node, double tick, boolean mirrored, String where);
    }

    private static void through(Look look) {
        for (Drawn move : all()) {
            for (var node : move.plan.graph().nodes().entrySet()) {
                for (boolean mirrored : new boolean[] {false, true}) {
                    double ticks = node.getValue().ticks();
                    for (double tick = 0; tick <= ticks; tick += 0.125) {
                        look.at(
                                move,
                                node.getKey(),
                                tick,
                                mirrored,
                                move.id
                                        + " "
                                        + node.getKey()
                                        + " tick "
                                        + tick
                                        + (mirrored ? " left-handed" : ""));
                    }
                }
            }
        }
    }

    @Test
    void fistsAndWeaponsAreWhereTheRunHasThem() {
        through((move, node, tick, mirrored, where) -> {
            Run run = move.run(node, mirrored);
            double time = run.time(tick);
            double at = run.part().from() + run.tick(time);
            int side = mirrored ? -1 : 1;
            boolean armed = run.track("off") != null;
            for (double pitch : new double[] {-60, -20, 0, 35, 80}) {
                double tilt = Math.clamp(pitch, -run.part().tilt(), run.part().tilt());
                Stance stance =
                        Drawing.body(move.clip, move.plan, node, at, mirrored)
                                .looking((float) Math.toRadians(tilt));
                Stand stand = new Stand(Vec3.ZERO, 0, pitch);
                for (boolean slim : new boolean[] {false, true}) {
                    Stance.Solved solved = stance.solve(side, slim, armed);
                    float aside = slim ? 0.5F : 1;
                    String here = where + " pitch " + pitch + (slim ? " slim" : "");
                    Vec3 main = blocks(Skeleton.fist(solved.main(), -side * aside));
                    Vec3 path = run.world("main", Vec3.ZERO, stand, time);
                    double off = main.distanceTo(path) / PIXEL;
                    assertTrue(off < 0.2, here + ": the fist is off by " + off + " pixels");
                    Vec3 tip = blocks(stance.main().blade().mul(16).add(stance.main().fist()));
                    path = run.world("main", new Vec3(0, 0, 16 * PIXEL), stand, time);
                    off = tip.distanceTo(path) / PIXEL;
                    assertTrue(off < 0.2, here + ": the tip is off by " + off + " pixels");
                    if (armed) {
                        Vec3 other = blocks(Skeleton.fist(solved.other(), side * aside));
                        path = run.world("off", Vec3.ZERO, stand, time);
                        off = other.distanceTo(path) / PIXEL;
                        assertTrue(off < 0.2, here + ": the other fist is off by " + off);
                    }
                    assertTrue(
                            solved.followed() < 6,
                            here + ": the body goes " + solved.followed() + " pixels after it");
                }
            }
        });
    }

    @Test
    void elbowsStayOnTheirSideAndFistsClosed() {
        through((move, node, tick, mirrored, where) -> {
            int side = mirrored ? -1 : 1;
            double at = move.plan.node(node).from() + tick;
            boolean armed = move.plan.track(node, "off") != null;
            double most = move.plan.node(node).tilt();
            for (double tilt : new double[] {-most, -most / 2, 0, most / 2, most}) {
                Stance stance =
                        Drawing.body(move.clip, move.plan, node, at, mirrored)
                                .looking((float) Math.toRadians(tilt));
                Stance.Solved solved = stance.solve(side, false, armed);
                String here = where + " looking down " + tilt;
                check(solved, solved.main(), stance.main(), -side, true, here);
                check(solved, solved.other(), stance.other(), side, armed, here);
            }
        });
    }

    private static void check(
            Stance.Solved solved, Limb arm, Stance.Hand hand, int x, boolean armed, String where) {
        float own = x * Stance.own(arm, solved.neck(), solved.chest(), x);
        assertTrue(own >= 0, where + ": an elbow is " + -own + " pixels past the breastbone");
        assertTrue(arm.bend().angle() <= 0, where + ": an elbow bends backwards");
        if (armed) {
            double tilt = Math.abs(Stance.tilt(arm, hand.blade(), x));
            assertTrue(tilt <= WRIST, where + ": the weapon tilts " + tilt + " degrees");
        }
    }

    @Test
    void nothingJumpsInsideAMove() {
        through((move, node, tick, mirrored, where) -> {
            double at = move.plan.node(node).from() + tick;
            int side = mirrored ? -1 : 1;
            boolean armed = move.plan.track(node, "off") != null;
            var now = Drawing.body(move.clip, move.plan, node, at, mirrored);
            var then = Drawing.body(move.clip, move.plan, node, at + 0.02, mirrored);
            Limb a = now.solve(side, false, armed).main();
            Limb b = then.solve(side, false, armed).main();
            Vector3f elbow = new Vector3f(-side, 4, 0);
            float far = a.point(new Vector3f(elbow)).distance(b.point(new Vector3f(elbow)));
            float fist = now.main().fist().distance(then.main().fist());
            // A joint can't be much faster than what it moves.
            assertTrue(far < 0.12 + 1.5 * fist, where + ": the elbow jumps " + far);
        });
    }

    @Test
    void theOwnArmComesFromOutOfSight() {
        int[] views = {0};
        through((move, node, tick, mirrored, where) -> {
            double at = move.plan.node(node).from() + tick;
            OwnHold[] own = Drawing.own(move.clip, at, mirrored);
            if (own == null) {
                return;
            }
            views[0]++;
            for (int hand = 0; hand < 2; hand++) {
                int side = (hand == 0) == mirrored ? -1 : 1;
                String here = where + (hand == 0 ? ", main hand" : ", other hand");
                outOfSight(own[hand], side, here);
                double tilt = Math.toDegrees(Math.asin(own[hand].forearm().dot(own[hand].blade())));
                assertTrue(Math.abs(tilt) < OWN_WRIST, here + ": tilts " + tilt);
            }
        });
    }

    /** Neither the arm's far end nor its inside may ever be seen, however wide the view is. */
    static void outOfSight(OwnHold own, int side, String where) {
        // Up to a field of view of 110 degrees, on a screen twice as wide as high.
        double high = Math.tan(Math.toRadians(55));
        Vector3f end = new Vector3f(own.fist()).fma(-6, own.forearm());
        boolean behind = end.z > -0.05;
        boolean beside =
                Math.abs(end.x) > 2 * high * -end.z + 0.2 || Math.abs(end.y) > high * -end.z + 0.2;
        assertTrue(behind || beside, where + ": one sees where the arm ends, " + end);
        assertTrue(own.clear(), where + ": the arm passes through the eyes");
        for (var quad : own.arm(side, false).quads()) {
            for (int i = 0; i < 4; i++) {
                Vector3f a = quad.corners()[i];
                Vector3f b = quad.corners()[(i + 1) % 4];
                if ((a.z > -0.05F) != (b.z > -0.05F)) {
                    // Where an edge of the box goes past the eyes.
                    Vector3f cut = new Vector3f(a).lerp(b, (-0.05F - a.z) / (b.z - a.z));
                    assertTrue(
                            Math.abs(cut.y) > 0.05 * high || Math.abs(cut.x) > 0.1 * high,
                            where + ": one looks into the arm at " + cut);
                }
            }
        }
    }

    @Test
    void somebodyWithoutAClipCarriesTheWeaponToo() {
        through((move, node, tick, mirrored, where) -> {
            int side = mirrored ? -1 : 1;
            double at = move.plan.node(node).from() + tick;
            boolean armed = move.plan.track(node, "off") != null;
            Stance stance =
                    Drawing.held(standing(side), move.plan, node, at, mirrored)
                            .carrying(side, armed);
            Stance.Solved solved = stance.solve(side, false, armed);
            Vector3f fist = Skeleton.fist(solved.main(), -side);
            assertEquals(0, fist.distance(stance.main().fist()), 0.1, where);
            assertTrue(
                    -side * Stance.own(solved.main(), solved.neck(), solved.chest(), -side) >= -1,
                    where + ": the elbow is on the other side");
        });
    }

    /** The game's own body, standing with its arms down. */
    static Stance standing(int side) {
        var none = new org.joml.Quaternionf();
        return new Stance(
                new Vector3f(0, 12, 0),
                none,
                none,
                none,
                new Stance.Hand(new Vector3f(-6 * side, 11, 0), new Vector3f(0, 0, 1), none),
                new Stance.Hand(new Vector3f(6 * side, 11, 0), new Vector3f(0, 0, 1), none),
                new Stance.Foot(new Vector3f(-1.9F * side, 24, 0), new Vector3f(0, 0, -1)),
                new Stance.Foot(new Vector3f(1.9F * side, 24, 0), new Vector3f(0, 0, -1)));
    }
}
