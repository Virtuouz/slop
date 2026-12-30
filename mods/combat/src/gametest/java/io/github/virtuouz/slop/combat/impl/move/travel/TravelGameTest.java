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
import io.github.virtuouz.slop.combat.impl.move.hit.Sweep;
import io.github.virtuouz.slop.combat.impl.move.hit.WorldField;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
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
    public void delayedMidairPacketCannotLiftReleasedFeet(GameTestHelper helper) {
        helper.setBlock(3, 1, 1, Blocks.STONE);
        Line line = new Line(helper, new Vec3(3.5, 2, 1.5), 0, false, (peer, tick) -> {});
        line.pause();
        ServerPlayer body = line.player;
        Vec3 start = body.position();
        Plan plan = BranchReplayGameTest.vault(helper);
        var ask = new Ask(plan.id(), 1.6, 1, 1, false, Set.of(Graph.From.SPRINT), Steering.NONE);
        Run run =
                Run.begin(1, plan, ask, body.server.getTickCount() - 3, leap -> true).orElseThrow();
        Walk walk = Walk.of(body);
        walk.runs(run);
        body.connection.handleMovePlayer(
                new ServerboundMovePlayerPacket.Pos(start.x, start.y + 1.34375, start.z, false));
        walk.rests();
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(
                            Math.abs(body.getY() - start.y) < 1e-5, "replayed airborne position");
                    line.close();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void liftMovesBladeAndBodyAndLandsOnce(GameTestHelper helper) {
        Plan plan = BranchReplayGameTest.vault(helper);
        var ask = new Ask(plan.id(), 1.6, 1, 1, false, Set.of(Graph.From.SPRINT), Steering.NONE);
        Run run = Run.begin(1, plan, ask, 0, leap -> true).orElseThrow();
        for (int lane : List.of(1, 4, 7)) {
            boolean roof = lane == 4;
            boolean ledge = lane == 7;
            for (int z = 0; z < 7; z++) {
                if (!ledge || z < 3) helper.setBlock(lane, 1, z, Blocks.STONE);
                if (roof) helper.setBlock(lane, 4, z, Blocks.STONE);
            }
            Line line =
                    new Line(
                            helper,
                            new Vec3(lane + .5, 2, ledge ? 2 : 1.5),
                            0,
                            false,
                            (peer, tick) -> {});
            ServerPlayer player = line.player;
            try {
                player.setKnownMovement(new Vec3(0, 0, .28));
                Sync.pin(player, "vault", "", 0, List.of());
                Vec3 start = player.position();
                Course course = new Course(player.getId(), run);
                for (int tick = 1; tick <= 6; tick++) {
                    if (lane == 1 && tick == 2) {
                        // First positions from an owner ahead of the server on a link.
                        player.setPos(player.position().add(0, .098, 0));
                        player.setOnGround(false);
                    }
                    Stand before = Travel.stand(player);
                    Footing initial = new Footing(tick, before, before, player.onGround());
                    course.tick(
                            initial,
                            new WorldField(line.hero),
                            this,
                            (current, stand, from, to) ->
                                    Travel.move(player, current, stand, initial.tick(), from, to));
                    double up = player.getY() - start.y;
                    if (tick == 1)
                        helper.assertTrue(
                                Math.abs(player.getZ() - start.z - .28) < 1e-5,
                                "lost sprint " + (player.getZ() - start.z));
                    if (tick == 4) {
                        helper.assertTrue(
                                up > 0
                                        && (roof
                                                ? up < .3
                                                : ledge
                                                        ? up < 1.34
                                                        : Math.abs(up - 1.34375) < 1e-5),
                                "peak in lane " + lane + " was " + up);
                        helper.assertTrue(
                                Math.abs(player.getBoundingBox().minY - start.y - up) < 1e-5,
                                "hurt box stayed down");
                        var blow = run.part().blows().getFirst();
                        Stand here = Travel.stand(player);
                        double tip = run.edge(blow, here, tick).getLast().y;
                        double low = run.edge(blow, here.at(start), tick).getLast().y;
                        helper.assertTrue(Math.abs(tip - low - up) < 1e-5, "blade stayed down");
                    }
                }
                helper.assertTrue(
                        player.onGround() && Math.abs(player.getY() - start.y) < 1e-5,
                        "missed floor");
                helper.assertTrue(!ledge || player.getZ() < start.z + 2, "went off edge");
                helper.assertTrue(landings == 1, "landings in lane " + lane + " " + landings);
                landings = 0;
            } finally {
                line.close();
            }
        }
        helper.succeed();
    }

    private int landings;

    @Override
    public void ground(Run run, String blow, Graph.Side side, Sweep.BlockTouch touch) {
        if (blow.isEmpty()) landings++;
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
