package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.engine.Wish;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class ApproachGameTest implements FabricGameTest {
    private static final Steering FORWARD = Steering.of(1, 0);

    private static Line lane(GameTestHelper test, int x, int duration, Line.Script script) {
        for (int z = 0; z < 8; z++) test.setBlock(x, 1, z, Blocks.STONE);
        Line line = new Line(test, new Vec3(x + .5, 2, 2.5), 0, false, script);
        line.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RABBIT_HIDE));
        line.twin.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RABBIT_HIDE));
        line.engine = PlayerMoves::input;
        // A server correction must not be able to make this comparison pass.
        line.predictOnly = true;
        test.runAfterDelay(duration, line::close);
        return line;
    }

    private static void expect(GameTestHelper test, Line line, String name) {
        var predicted = line.own.run();
        var actual = Engine.of(line.player).orElse(null);
        test.assertTrue(
                actual != null
                        && predicted != null
                        && name.equals(actual.node())
                        && name.equals(predicted.node())
                        && actual.steered() == predicted.steered()
                        && actual.action() == predicted.action(),
                "expected "
                        + name
                        + " got server "
                        + (actual == null ? "none" : actual.node())
                        + " predicted "
                        + (predicted == null ? "none" : predicted.node()));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hopGroundCrouchJump(GameTestHelper test) {
        Line wire =
                lane(
                        test,
                        3,
                        65,
                        (line, tick) -> {
                            if (tick == 1) line.keys = new Vec3(0, 0, 1);
                            if (tick == 4 || tick == 46) line.twin.jumpFromGround();
                            if (tick == 9) line.keys = Vec3.ZERO;
                            if (tick == 27 || tick == 34) {
                                line.twin.setShiftKeyDown(tick == 27);
                                line.player.setShiftKeyDown(tick == 27);
                            }
                            if (tick == 9 || tick == 14 || tick == 25 || tick == 42)
                                line.tap(FORWARD);
                        });
        // GameTest callbacks run before the server step. Sample after it on the wire.
        List<Boolean> supported = new ArrayList<>();
        List<Vec3> actual = new ArrayList<>();
        wire.world =
                () -> {
                    supported.add(wire.player.onGround());
                    actual.add(wire.player.position());
                };
        test.runAfterDelay(13, () -> expect(test, wire, "aerial"));
        test.runAfterDelay(21, () -> expect(test, wire, "ground"));
        test.runAfterDelay(33, () -> expect(test, wire, "low"));
        test.runAfterDelay(
                53,
                () -> {
                    expect(test, wire, "jump");
                    test.assertTrue(
                            !supported.get(11) && supported.get(19) && !supported.get(51),
                            "ground flags " + supported);
                    for (int tick : List.of(11, 19, 33, 51)) {
                        var server = actual.get(tick);
                        var twin = wire.way.get(tick - 1);
                        test.assertTrue(
                                server.distanceTo(twin) < .1,
                                "feet at " + tick + " " + server + " vs " + twin);
                    }
                });
        test.runAfterDelay(66, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void heldDirectionSpendsOneStep(GameTestHelper test) {
        for (int x = 1; x <= 7; x++)
            for (int z = 0; z < 8; z++) test.setBlock(x, 1, z, Blocks.STONE);
        for (var way : StepWay.values()) {
            var key =
                    new Steering(
                            way == StepWay.LEFT || way == StepWay.RIGHT ? StepWay.NONE : way,
                            way == StepWay.LEFT || way == StepWay.RIGHT ? way : StepWay.NONE);
            Line wire =
                    lane(
                            test,
                            switch (way) {
                                case LEFT -> 6;
                                case RIGHT -> 2;
                                case FORWARD -> 3;
                                case BACK -> 5;
                                case NONE -> 4;
                            },
                            24,
                            (line, tick) -> {
                                if (tick == 3) line.tap();
                                if (tick == 9) line.tap(key);
                            });
            Vec3 start = wire.player.position();
            test.runAfterDelay(
                    22,
                    () -> {
                        expect(test, wire, way == StepWay.NONE ? "still" : way.key());
                        Vec3 end = start.add(way.in(0).scale(.6));
                        test.assertTrue(
                                wire.player.position().distanceTo(end) < .01
                                        && wire.twin.position().distanceTo(end) < .01,
                                way
                                        + " expected "
                                        + end
                                        + " got "
                                        + wire.player.position()
                                        + " and "
                                        + wire.twin.position());
                    });
        }
        test.runAfterDelay(25, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void movementAtYield(GameTestHelper test) {
        int lane = 0;
        for (String name : List.of("rise", "fall", "land", "run", "drift")) {
            Line wire =
                    lane(
                            test,
                            ++lane,
                            24,
                            (line, tick) -> {
                                if (tick == 3 || tick == 9) line.tap();
                                if (tick
                                        == switch (name) {
                                            case "rise" -> 13;
                                            case "fall" -> 7;
                                            case "land" -> 4;
                                            default -> -1;
                                        }) line.twin.jumpFromGround();
                                if (tick == 13 && name.equals("run")) {
                                    line.twin.setSprinting(true);
                                    line.player.setSprinting(true);
                                }
                                if (tick == 13 && name.equals("drift"))
                                    line.keys = new Vec3(0, 0, 1);
                            });
            test.runAfterDelay(20, () -> expect(test, wire, name));
        }
        test.runAfterDelay(25, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void openerPriorityAndHopExpiry(GameTestHelper test) {
        Line wire = lane(test, 3, 2, (line, tick) -> {});
        var player = wire.twin;
        var motion = new Rules.Movement(player);
        class Probe {
            void check(String node, Steering keys, boolean roll) {
                var ask = Wish.of(player, Graph.Input.LIGHT, keys, roll, false).orElseThrow();
                var plan = MoveData.plan(player.registryAccess(), ask.move()).orElseThrow();
                Run run =
                        Rules.begin(player, motion, Graph.Input.LIGHT, 1, plan, ask, 1, r -> true)
                                .orElseThrow();
                test.assertTrue(node.equals(run.node()), node + " got " + run.node());
            }
        }
        var probe = new Probe();
        probe.check("roll", FORWARD, true);
        player.setShiftKeyDown(true);
        probe.check("low", FORWARD, false);
        player.setShiftKeyDown(false);
        player.setOnGround(false);
        player.setPos(player.position().add(0, -.1, .25));
        motion.observe(player);
        probe.check("fall", FORWARD, false);
        player.setOnGround(true);
        motion.observe(player);
        probe.check("land", FORWARD, false);
        player.setOnGround(false);
        player.setPos(player.position().add(0, .42, .2));
        motion.observe(player);
        probe.check("aerial", FORWARD, false);
        for (int i = 0; i < 10; i++) {
            player.setPos(player.position().add(0, -.01, .2));
            motion.observe(player);
            probe.check(i == 9 ? "fall" : "aerial", FORWARD, false);
        }
        test.runAfterDelay(3, test::succeed);
    }
}
