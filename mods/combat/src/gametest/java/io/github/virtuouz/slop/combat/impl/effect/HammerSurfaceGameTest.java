package io.github.virtuouz.slop.combat.impl.effect;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class HammerSurfaceGameTest implements FabricGameTest {
    private static <T> T read(String file, Codec<T> codec) {
        try (var reader =
                new InputStreamReader(
                        HammerSurfaceGameTest.class.getResourceAsStream(
                                "/hammerFixture/" + file + ".json"),
                        StandardCharsets.UTF_8)) {
            return codec.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void drumPath(GameTestHelper test) {
        var id = net.minecraft.resources.ResourceLocation.parse("sketch:cut");
        var plan =
                new Plan(
                        id,
                        read("graph/cut", Graph.CODEC),
                        Map.of(
                                "main_slam",
                                read("path/main_slam", BladePath.CODEC),
                                "vault",
                                read("path/vault", BladePath.CODEC),
                                "wheel_air",
                                read("path/wheel_air", BladePath.CODEC),
                                "quake",
                                read("path/quake", BladePath.CODEC),
                                "stake_left",
                                read("path/stake_left", BladePath.CODEC),
                                "stake_right",
                                read("path/stake_right", BladePath.CODEC)),
                        read("profile/cut", Profile.CODEC));
        for (String node :
                List.of("vault", "main_slam", "wheel_air", "quake", "stake_left", "stake_right")) {
            var run =
                    Run.at(
                            1,
                            plan,
                            new Ask(id, .6, 1, 1, false, Set.of(), Steering.NONE),
                            node,
                            -1,
                            StepWay.NONE,
                            0,
                            0,
                            0,
                            false);
            var cues =
                    switch (node) {
                        case "vault", "wheel_air" -> Set.of("heave");
                        case "quake" -> Set.of("quake");
                        case "stake_left", "stake_right" -> Set.of("stake");
                        default -> Set.<String>of();
                    };
            var strikes = new java.util.ArrayList<Integer>();
            double last = -1;
            for (double t = .5; t <= run.end(); t += .125) {
                if (run.airPhase() != null && run.tick(t) < run.airPhase().fall()) continue;
                Vec3 point = sole(run, t);
                if (point.y > HammerContact.clearance(cues)) continue;
                if (t - last > .375) {
                    Vec3 v = center(run, t).subtract(center(run, t - .5)).scale(2);
                    int grade =
                            HammerContact.impact(
                                    run,
                                    run.tick(t),
                                    new Vec3(v.x, 2 * (point.y - sole(run, t - .5).y), v.z),
                                    HammerContact.weight(run, run.tick(t)),
                                    cues);
                    if (grade >= 2) strikes.add(grade);
                }
                last = t;
            }
            test.assertTrue(strikes.equals(List.of(3)), node + " impacts " + strikes);
        }
        test.succeed();
    }

    private static Vec3 center(Run run, double t) {
        var head = run.plan().graph().edges().get("head");
        return run.world(
                "main",
                head.getFirst().lerp(head.getLast(), .5),
                new Stand(run.stepped(t), 0, 0),
                t);
    }

    private static Vec3 sole(Run run, double t) {
        var head = run.plan().graph().edges().get("head");
        var body = new Stand(run.stepped(t), 0, 0);
        return HammerContact.sole(
                run.world("main", head.getFirst(), body, t),
                run.world("main", head.getLast(), body, t));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void surfaces(GameTestHelper test) {
        var pos = new BlockPos(1, 1, 1);
        var world = test.getLevel();
        Vec3 center = Vec3.atBottomCenterOf(test.absolutePos(pos));
        test.setBlock(pos.above(2), Blocks.STONE);
        for (var block :
                new net.minecraft.world.level.block.Block[] {
                    Blocks.STONE,
                    Blocks.GRASS_BLOCK,
                    Blocks.SAND,
                    Blocks.OAK_PLANKS,
                    Blocks.SNOW,
                    Blocks.WATER
                }) {
            test.setBlock(pos, block);
            var floor = HammerContact.below(world, center.add(0, 1.1, 0), 1.2);
            test.assertTrue(floor != null && floor.state().is(block), "wrong material " + block);
            test.assertTrue(floor.water() == (block == Blocks.WATER), "water");
            double expected = block == Blocks.SNOW ? .125 : block == Blocks.WATER ? 8. / 9 : 1;
            test.assertTrue(Math.abs(floor.point().y - center.y - expected) < .001, "top " + block);
        }
        test.setBlock(pos, Blocks.OAK_STAIRS);
        var north = HammerContact.below(world, center.add(0, 1, -.3), 1);
        var south = HammerContact.below(world, center.add(0, 1, .3), 1);
        test.assertTrue(
                north != null && south != null && Math.abs(north.point().y - south.point().y) == .5,
                "both steps");
        test.assertTrue(HammerContact.below(world, center.add(1, 1, 0), .2) == null, "open edge");
        test.assertTrue(
                HammerContact.grade(new Vec3(1, -.1, 0), 1) == 1
                        && HammerContact.grade(new Vec3(0, -.5, 0), 1) == 2
                        && HammerContact.grade(new Vec3(0, -1, 0), 1) == 3,
                "angle and speed");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bladeClearance(GameTestHelper test) {
        var pos = new BlockPos(1, 1, 1);
        var world = test.getLevel();
        Vec3 center = Vec3.atBottomCenterOf(test.absolutePos(pos));
        for (var state :
                List.of(
                        Blocks.STONE_SLAB.defaultBlockState(),
                        Blocks.OAK_STAIRS.defaultBlockState(),
                        Blocks.SNOW
                                .defaultBlockState()
                                .setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 3),
                        Blocks.WATER.defaultBlockState())) {
            test.setBlock(pos, state);
            for (double dz : new double[] {-.3, .3}) {
                var at = center.add(0, 1, dz);
                var floor = HammerContact.below(world, at, 1);
                test.assertTrue(floor != null, "surface");
                var near = ScytheCut.floor(world, floor.point().add(0, .35, 0));
                test.assertTrue((near == null) == state.is(Blocks.WATER), "clearance " + state);
                test.assertTrue(
                        ScytheCut.floor(world, floor.point().add(0, .351, 0)) == null, "above cut");
                test.assertTrue(
                        world.getBlockState(test.absolutePos(pos)) == state, "surface unchanged");
            }
        }
        test.succeed();
    }
}
