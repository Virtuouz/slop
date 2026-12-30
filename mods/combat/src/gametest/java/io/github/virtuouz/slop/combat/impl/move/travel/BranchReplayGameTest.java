package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** R10: what the first answer changes while the predicted node still runs. */
public final class BranchReplayGameTest implements FabricGameTest {
    private static final int INPUT = 11;

    private static Player player(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        Player body = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 start = helper.absoluteVec(new Vec3(4.5, 2, 1.5));
        body.moveTo(start.x, start.y, start.z, 0, 0);
        body.setOnGround(true);
        body.setDeltaMovement(0, Stride.STANDING, 0);
        return body;
    }

    private static Plan stock(GameTestHelper helper, String name) {
        return MoveData.plan(
                        helper.getLevel().registryAccess(),
                        ResourceLocation.parse("slop_combat:" + name))
                .orElseThrow();
    }

    private static Graph.WayIn way(Optional<Graph.From> from, double x) {
        return new Graph.WayIn(
                from,
                "wrath",
                List.of(new Graph.Place(0, Vec3.ZERO), new Graph.Place(3, new Vec3(x, 0, 0))));
    }

    /** Give the sword two ways into the same cut, keeping its clock and blade path. */
    private static Plan sword(GameTestHelper helper) {
        Plan sword = stock(helper, "sword");
        Graph graph = sword.graph();
        List<Graph.WayIn> ways =
                List.of(way(Optional.of(Graph.From.SPRINT), 0.5), way(Optional.empty(), -0.5));
        Graph branches =
                new Graph(
                        graph.clock(),
                        ways,
                        graph.edges(),
                        graph.nodes(),
                        graph.shoulders(),
                        graph.keep());
        return new Plan(sword.id(), branches, sword.paths());
    }

    private static Ask ask(Plan plan, Graph.From from, boolean mirrored, double speed) {
        return new Ask(plan.id(), speed, 1, 1, mirrored, Set.of(from), Steering.NONE);
    }

    private static Prediction predict(Player body, Plan plan) {
        Prediction own =
                new Prediction(
                        body,
                        Crowd.of(body),
                        id -> Optional.of(plan).filter(p -> p.id().equals(id)),
                        0);
        Ask ask = ask(plan, Graph.From.SPRINT, false, 1.6);
        own.press(Graph.Input.LIGHT, Steering.NONE, INPUT, 0, () -> Optional.of(ask));
        return own;
    }

    private static Vec3 tip(Run run, Stand start, double time) {
        Stand at =
                new Stand(start.feet().add(Travel.gone(run, 0, time, start.yaw())), start.yaw(), 0);
        return run.edge(run.part().blows().getFirst(), at, time).getLast();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sameNodeKeepsThePredictedBranch(GameTestHelper helper) {
        Player body = player(helper);
        Plan plan = sword(helper);
        Stand start = Travel.stand(body);
        Ask opposite = ask(plan, Graph.From.GROUND, false, 1.6);
        Ask mirrored = ask(plan, Graph.From.SPRINT, true, 1.6);
        Ask faster = ask(plan, Graph.From.SPRINT, false, 2);
        for (int action : new int[] {1, 7}) {
            for (Ask answer : List.of(opposite, mirrored, faster)) {
                Prediction own = predict(body, plan);
                Run before = own.run();
                Run server = Run.begin(action, plan, answer, 0, run -> false).orElseThrow();
                own.told(RunMessage.of(body.getId(), INPUT, server, start, 0));
                Run after = own.run();
                String trial = "action " + action + ", " + answer;
                helper.assertTrue(
                        after.action() == action && after.node().equals(server.node()), trial);
                // N2 must replace the predicted branch even when the node matches.
                helper.assertTrue(
                        after.way() == before.way() && after.ask().equals(before.ask()), trial);
                helper.assertTrue(after.pose("main", 4).equals(before.pose("main", 4)), trial);
                Vec3 predicted = tip(after, start, 4);
                Vec3 accepted = tip(server, start, 4);
                helper.assertTrue(predicted.equals(tip(before, start, 4)), trial);
                if (answer.equals(opposite)) {
                    helper.assertTrue(after.way() == 0 && server.way() == 1, trial);
                    helper.assertTrue(after.pose("main", 4).equals(server.pose("main", 4)), trial);
                    helper.assertTrue(
                            predicted.subtract(accepted).distanceTo(new Vec3(1, 0, 0)) < 1.0E-6,
                            trial);
                } else {
                    helper.assertTrue(predicted.distanceTo(accepted) > 0.01, trial);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherNodeReplacesThePrediction(GameTestHelper helper) {
        Player body = player(helper);
        Prediction own = predict(body, sword(helper));
        Run middle = own.run().linked("middle", Steering.NONE, 0);
        own.told(RunMessage.of(body.getId(), INPUT, middle, own.stand(), 0));
        helper.assertTrue(
                own.run().node().equals("middle") && own.run().action() == middle.action(),
                "middle was not adopted");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sameNodeTakesTheServersWayPastTheEnemy(GameTestHelper helper) {
        Player body = player(helper);
        var enemy = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(4.5, 2, 3.5));
        Prediction own = predict(body, stock(helper, "passing_cut"));
        Stand start = own.stand();
        Run server = own.run();
        own.travel();
        own.tick(1);
        Run left = own.run();
        helper.assertTrue(
                left.passes() && left.passed().way().get(1).x > 0, "expected a left pass");

        // Only the server sees the wall when choosing its route.
        for (int z = 0; z < 9; z++) {
            helper.setBlock(new BlockPos(5, 2, z), Blocks.STONE);
            helper.setBlock(new BlockPos(5, 3, z), Blocks.STONE);
        }
        Run.Passed right = Pass.find(server, start, body, Crowd.of(body), new WorldRoom(body));
        helper.assertTrue(
                right.body() == enemy.getId() && right.way().get(1).x < 0, "expected a right pass");
        server = server.passing(right);
        own.told(RunMessage.of(body.getId(), INPUT, server, start, 1));
        helper.assertTrue(right.same(own.run().passed()), "kept the left route");
        for (int tick = 2; tick <= 20; tick++) {
            own.travel();
            own.tick(tick);
            Vec3 expected = start.feet().add(server.passedBy(tick));
            helper.assertTrue(
                    body.position().distanceTo(expected) < 0.01,
                    "off route at " + tick + ": " + body.position() + " expected " + expected);
        }
        helper.assertTrue(
                Math.abs(Mth.wrapDegrees(own.stand().yaw() - 180)) < 2,
                "facing " + own.stand().yaw());
        helper.succeed();
    }
}
