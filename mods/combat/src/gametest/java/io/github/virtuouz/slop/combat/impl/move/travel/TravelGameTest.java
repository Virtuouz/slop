package io.github.virtuouz.slop.combat.impl.move.travel;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.engine.Course;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.hit.WorldField;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** R06. Remove the stop immediately after the step, while the cut is still active. */
public final class TravelGameTest implements FabricGameTest, Course.Striker {
    @Override
    public boolean able(Run run) {
        return true;
    }

    @Override
    public boolean strike(Run run, Graph.Blow blow, Contact contact) {
        return false;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noDebtAfterAWallOrAnApproachingTarget(GameTestHelper helper) {
        for (int z = 1; z <= 7; z++) helper.setBlock(new BlockPos(3, 1, z), Blocks.STONE);
        var id = ResourceLocation.parse("slop_combat:sword");
        var plan = MoveData.plan(helper.getLevel().registryAccess(), id).orElseThrow();
        var ask = new Ask(id, 2, 1, 1, false, Set.of(Graph.From.GROUND), Steering.NONE);
        Run wrath = Run.begin(1, plan, ask, 0, leap -> true).orElseThrow();
        Run middle = wrath.linked("middle", Steering.NONE, wrath.end());
        Run heavy = twoHandStep(plan);
        for (double room : new double[] {.6, .3, 0}) {
            for (boolean crowd : List.of(false, true)) {
                replay(helper, middle, room, crowd, 7, 10);
                replay(helper, heavy, room, crowd, 6, 14);
            }
        }
        helper.succeed();
    }

    // Movement fixture for the planned fourth ultra light at speed .8, ticks 5–13.
    private static Run twoHandStep(Plan sword) {
        var json =
                JsonParser.parseString(
                        """
                        {
                          "clock":{"swing":12.5}, "ways":[{"to":"down"}],
                          "nodes":{"down":{"ticks":18.75, "clip":"slop_combat:sword", "distance":0.9,
                            "step":[[0,0,0,0],[2.5,0,0,0],[6.5,0,0,0.6]],
                            "blows":[]}}
                        }
                        """);
        Graph graph = Graph.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        var id = ResourceLocation.parse("slop_combat_test:down");
        Plan plan = Plan.of(id, graph, clip -> sword.paths().get("middle")).getOrThrow();
        var ask = new Ask(id, .8, 1, 1, false, Set.of(Graph.From.GROUND), Steering.NONE);
        return Run.begin(1, plan, ask, 0, leap -> true).orElseThrow();
    }

    private void replay(
            GameTestHelper helper, Run run, double room, boolean crowd, int first, int remove) {
        Line line = new Line(helper, new Vec3(3.5, 2, 2.5), 0, false, (peer, tick) -> {});
        ServerPlayer player = line.player;
        BlockPos wall = new BlockPos(3, 2, 4);
        Vec3 start =
                Vec3.atBottomCenterOf(helper.absolutePos(wall))
                        .add(0, 0, -.5 - player.getBbWidth() / 2 - room);
        player.moveTo(start.x, start.y, start.z, 0, 0);
        player.setOnGround(true);
        helper.assertTrue(!Travel.split(player), "Unpinned player used trial movement");
        Sync.pin(player, "trial", "", 0, List.of());
        helper.assertTrue(Travel.split(player), "Missing trial movement");
        Mob target =
                crowd ? helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.5, 2, 6)) : null;
        if (!crowd) {
            helper.setBlock(wall, Blocks.STONE);
            helper.setBlock(wall.above(), Blocks.STONE);
        }
        try {
            Course course = new Course(player.getId(), run);
            for (int tick = first; tick <= remove; tick++) {
                if (tick == remove) {
                    helper.setBlock(wall, Blocks.AIR);
                    helper.setBlock(wall.above(), Blocks.AIR);
                    if (target != null) target.discard();
                } else if (target != null) {
                    double extra = tick == first && room > 0 ? .2 : 0;
                    target.setPos(start.add(0, 0, room + .9 + target.getBbWidth() / 2 + extra));
                }
                Stand before = Travel.stand(player);
                Footing initial = new Footing(tick, before, before, true);
                course.tick(
                        initial,
                        new WorldField(line.hero),
                        this,
                        (current, stand, from, to) ->
                                Travel.move(player, current, stand, initial.tick(), from, to));
                helper.assertTrue(player.onGround(), "Lost the floor in tick " + tick);
                double moved = player.getZ() - start.z;
                double expected = Math.min(room, run.stepped(tick).z);
                helper.assertTrue(
                        Math.abs(moved - expected) < 1e-5,
                        "crowd="
                                + crowd
                                + " room="
                                + room
                                + " tick="
                                + tick
                                + " expected "
                                + expected
                                + " got "
                                + moved);
            }
        } finally {
            line.close();
            if (target != null) target.discard();
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void serverMovesMiddleInTickSevenOnlyForAPinnedTrial(GameTestHelper helper) {
        for (int x : new int[] {2, 6}) {
            for (int z = 1; z <= 6; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        Line stock = new Line(helper, new Vec3(2.5, 2, 2.5), 0, false, (peer, tick) -> {});
        Line trial = new Line(helper, new Vec3(6.5, 2, 2.5), 0, false, (peer, tick) -> {});
        Sync.pin(trial.player, "trial", "", 0, List.of());
        var id = ResourceLocation.parse("slop_combat:sword");
        var ask = new Ask(id, 2, 1, 1, false, Set.of(Graph.From.GROUND), Steering.NONE);
        for (Line line : List.of(stock, trial)) {
            line.pause();
            Engine.start(line.hero, 1, ask).orElseThrow();
            helper.runAfterDelay(
                    6,
                    () ->
                            helper.assertTrue(
                                    Engine.press(line.player, Graph.Input.LIGHT, Steering.NONE),
                                    "Link refused"));
        }
        // Game tests run before the engine's end-of-tick callback.
        double start = trial.player.getZ();
        helper.runAfterDelay(
                8,
                () -> {
                    helper.assertTrue(
                            Math.abs(stock.player.getZ() - start - .7) < 1e-5, "V1 moved early");
                    helper.assertTrue(
                            Math.abs(trial.player.getZ() - start - .778) < 1e-5,
                            "Trial distance at tick 7: " + (trial.player.getZ() - start));
                });
        helper.runAfterDelay(
                9,
                () -> {
                    for (Line line : List.of(stock, trial)) {
                        helper.assertTrue(
                                Math.abs(line.player.getZ() - start - 1.068) < 1e-5,
                                "Distance at tick 8: " + (line.player.getZ() - start));
                        line.close();
                    }
                    helper.succeed();
                });
    }
}
