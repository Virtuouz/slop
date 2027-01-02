package io.github.virtuouz.slop.combat.impl.move.travel;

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
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.engine.Course;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ScytheGameTest implements FabricGameTest {
    private static <T> T read(String file, Codec<T> codec) {
        try (var reader =
                new InputStreamReader(
                        ScytheGameTest.class.getResourceAsStream(
                                "/scytheFixture/" + file + ".json"),
                        StandardCharsets.UTF_8)) {
            return codec.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Plan plan() {
        return plan("scythe");
    }

    private static Plan plan(String file) {
        Graph graph = read("graph/" + file, Graph.CODEC);
        Map<String, BladePath> paths = new java.util.HashMap<>();
        for (String name : graph.nodes().keySet())
            paths.put(name, read("path/" + name, BladePath.CODEC));
        return new Plan(
                ResourceLocation.parse("sketch:" + file),
                graph,
                paths,
                read("profile/" + file, Profile.CODEC));
    }

    private record Lane(Target target) implements Field {
        @Override
        public List<Target> near(AABB box) {
            return List.of(target);
        }

        @Override
        public boolean clear(Vec3 a, Vec3 b) {
            return true;
        }

        @Override
        public double eyes() {
            return 1.62;
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void orbit(GameTestHelper test) {
        var plan = plan();
        var ask = new Ask(plan.id(), 1, 1, 1, false, Set.of(), Steering.NONE);
        for (String side : List.of("wide_left", "wide_right")) {
            Run run = Run.opening(1, plan, ask, side, 0, 0);
            int lap = 1;
            for (double tick : new double[] {14, 23, 31}) {
                var auto = Rules.Order.automatic(run);
                test.assertTrue(auto.due(run) == tick, "orbit decision " + tick);
                test.assertTrue(
                        Rules.choose(run, auto, tick, Set.of()).isEmpty(), "miss ends spin");
                var target =
                        Rules.choose(run, auto, tick, Set.of(Profile.Condition.HURT)).orElseThrow();
                test.assertTrue(target.node().equals(side + ++lap), "next lap");
                run = run.struck().linked(plan, ask, target.node(), tick, 0, true);
                test.assertTrue(!run.hurt(), "each lap needs its own hit");
            }
            test.assertTrue(run.end() == 47, "full spin recovery");
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "scythe_angles")
    public void windupReach(GameTestHelper test) {
        var plan = plan();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var origin = test.absoluteVec(new Vec3(3.5, 2, 1.5));
        for (int x = 0; x <= 7; x++)
            for (int z = 0; z <= 8; z++) test.setBlock(x, 1, z, Blocks.STONE);
        var failures = new java.util.ArrayList<String>();
        for (String name : plan.graph().nodes().keySet()) {
            if (name.startsWith("wide_")) continue;
            for (double gap : new double[] {2, 3})
                for (int degrees : new int[] {-30, 30}) {
                    var ask = new Ask(plan.id(), 1, 1, 1, false, Set.of(), Steering.NONE);
                    var run = Run.opening(1, plan, ask, name, 0, 0);
                    var hits = lane(test, player, origin, run, gap, Math.toRadians(degrees), false);
                    for (var blow : run.part().blows())
                        if (!hits.contains(blow.id()))
                            failures.add(blow.id() + " " + gap + " " + degrees);
                }
        }
        test.assertTrue(failures.isEmpty(), "Missed " + failures);
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "scythe_special")
    public void special(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var origin = test.absoluteVec(new Vec3(3.5, 2, 1.5));
        for (int x = 0; x <= 7; x++)
            for (int z = 0; z <= 8; z++) test.setBlock(x, 1, z, Blocks.STONE);
        var plan = plan("scythe_special");
        var ask = new Ask(plan.id(), 1, 1, 1, false, Set.of(), Steering.NONE);
        var hits = new java.util.HashSet<String>();
        for (double gap : new double[] {2, 2.5, 3, 3.5, 4, 4.5}) {
            var run = Run.opening(1, plan, ask, "close_special", 0, 0).passing(Run.Passed.NONE);
            test.assertTrue(run.end() == 61, "guard timing");
            hits.addAll(lane(test, player, origin, run, gap, 0, false));
        }
        test.assertTrue(hits.size() == 5, "special passes " + hits);
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "scythe_abilities")
    public void abilities(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var origin = test.absoluteVec(new Vec3(3.5, 2, 1.5));
        for (int x = 0; x <= 7; x++)
            for (int z = 0; z <= 8; z++) test.setBlock(x, 1, z, Blocks.STONE);
        var required = plan().profile().rules().orElseThrow().binding().required();
        for (String name : List.of("scythe_harvest", "scythe_halo")) {
            var plan = plan(name);
            test.assertTrue(required.contains(plan.id()), "missing ability " + name);
            var ask = new Ask(plan.id(), 1, 1, 1, false, Set.of(), Steering.NONE);
            for (boolean large : List.of(false, true)) {
                double gap = large ? (name.endsWith("halo") ? 4.65 : 3.1) : 2.75;
                var run = Run.opening(1, plan, ask, name, 0, 0);
                var hits = lane(test, player, origin, run, gap, 0, large);
                if (large && name.endsWith("halo"))
                    test.assertTrue(
                            hits.containsAll(
                                    Set.of("scythe_ring_1", "scythe_ring_2", "scythe_ring_3")),
                            "missed pass " + hits);
                else if (large)
                    test.assertTrue(
                            hits.containsAll(Set.of("scythe_large_1", "scythe_large_2")),
                            "missed pull " + hits);
                else test.assertTrue(hits.contains(name + "_1"), "no contact " + name);
            }
        }
        test.succeed();
    }

    private static Set<String> lane(
            GameTestHelper test,
            net.minecraft.world.entity.player.Player player,
            Vec3 origin,
            Run run,
            double gap,
            double angle,
            boolean large) {
        player.setPos(origin);
        player.setYRot(0);
        player.setOnGround(true);
        var at = new Vec3(3.5 + gap * Math.sin(angle), 2, 1.5 + gap * Math.cos(angle));
        net.minecraft.world.entity.Mob zombie =
                large ? test.spawn(EntityType.RAVAGER, at) : test.spawn(EntityType.ZOMBIE, at);
        zombie.setNoAi(true);
        zombie.setYRot(180);
        zombie.setTarget(player);
        zombie.setOnGround(true);

        if (run.node().startsWith("scythe_")) {
            String expected =
                    large
                            ? (run.node().endsWith("halo") ? "scythe_ring" : "scythe_large")
                            : run.node();
            run = Rules.beginAbility(player, 1, run.plan(), run.ask(), 0, r -> true).orElseThrow();
            test.assertTrue(
                    expected.equals(run.node()), "expected " + expected + " got " + run.node());
        }
        var stride = new Stride(player, Crowd.of(player), Stride.STANDING);
        var course = new Course(player.getId(), run);
        var stand = new Stand(origin, 0, 0);
        var hit = new java.util.HashSet<String>();
        var strike =
                new Course.Striker() {
                    public boolean able(Run r) {
                        return true;
                    }

                    public boolean strike(Run r, Graph.Blow blow, Contact c) {
                        if (c.power() == 1) hit.add(blow.id());

                        return true;
                    }
                };
        for (int tick = 1;
                tick <= Math.ceil(run.time(run.part().blows().getLast().at().end()));
                tick++) {
            var box = zombie.getBoundingBox();
            stride.go(run, stand, tick);
            zombie.tick();
            var after =
                    Travel.turned(
                            run,
                            stand,
                            stand.at(player.position()),
                            tick,
                            Travel.mark(run, player, Crowd.of(player)));
            course.tick(
                    new Footing(tick, stand, after, player.onGround()),
                    new Lane(new Target(zombie.getId(), box, zombie.getBoundingBox())),
                    strike);
            stand = after;
        }

        zombie.discard();
        return hit;
    }
}
