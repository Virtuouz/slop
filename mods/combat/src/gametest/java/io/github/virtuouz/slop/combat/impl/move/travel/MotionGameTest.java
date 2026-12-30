package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.Staminas;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.core.api.combat.RollStrikes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class MotionGameTest implements FabricGameTest {
    private static final Map<UUID, Integer> OFFERS = new HashMap<>();

    static {
        RollStrikes.offer(
                ResourceLocation.parse("slop_combat_test:motion"),
                new RollStrikes.Stride() {
                    @Override
                    public double blocks(ServerPlayer player, boolean heavy) {
                        return OFFERS.containsKey(player.getUUID()) ? 7 : 0;
                    }

                    @Override
                    public void taken(ServerPlayer player, Entity target) {
                        OFFERS.merge(player.getUUID(), 1, Integer::sum);
                    }
                });
    }

    private static Line lane(GameTestHelper test, int x, Line.Script script) {
        for (int z = 0; z < 8; z++) test.setBlock(x, 1, z, Blocks.STONE);
        Line line = new Line(test, new Vec3(x + .5, 2, 1.5), 0, false, script);
        line.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT));
        line.twin.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT));
        line.engine = PlayerMoves::input;
        Sync.pin(line.player, "exits", "", Double.NaN, List.of());
        test.runAfterDelay(25, line::close);
        return line;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shieldCancelsTheTrialStepAndBufferedReturn(GameTestHelper test) {
        Line wire =
                lane(
                        test,
                        2,
                        (line, tick) -> {
                            if (tick == 1) {
                                line.player.setItemInHand(
                                        InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                                line.twin.setItemInHand(
                                        InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                            }
                            if (tick == 3 || tick == 8) line.tap();
                            if (tick == 9) {
                                test.assertTrue(
                                        line.own.run() != null
                                                && Engine.of(line.player).isPresent(),
                                        "no cut");
                                line.own.guard();
                                line.player.startUsingItem(InteractionHand.OFF_HAND);
                                test.assertTrue(line.player.isBlocking(), "shield delayed");
                                line.player.stopUsingItem();
                            }
                        });
        test.runAfterDelay(
                19,
                () -> {
                    test.assertTrue(
                            wire.own.run() == null && Engine.of(wire.player).isEmpty(),
                            "returned after guard");
                    test.assertTrue(wire.apart() < .1, "guard travel diverged " + wire.apart());
                });
        test.runAfterDelay(26, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void jumpDuringStepAndAfter(GameTestHelper test) {
        for (int x = 1; x <= 4; x++) {
            int jump =
                    switch (x) {
                        case 1, 4 -> 4;
                        case 2 -> 6;
                        default -> 9;
                    };
            if (x == 4) for (int z = 1; z <= 3; z++) test.setBlock(x, 4, z, Blocks.STONE);
            Line wire =
                    lane(
                            test,
                            x,
                            (line, tick) -> {
                                if (tick == 3 || tick == 8) line.tap();
                                if (tick == jump) line.twin.jumpFromGround();
                            });
            int offset =
                    switch (x) {
                        case 1 -> 1;
                        case 4 -> 0;
                        default -> 2;
                    };
            test.runAfterDelay(
                    14,
                    () -> {
                        test.assertTrue(
                                wire.real.get(jump + 1).y > wire.real.getFirst().y,
                                "late takeoff "
                                        + jump
                                        + " server "
                                        + wire.real
                                        + " client "
                                        + wire.way);
                        Run run = Engine.of(wire.player).orElseThrow();
                        test.assertTrue(
                                run.node().equals("return")
                                        && Math.abs(run.tick(run.start()) - offset) < .001,
                                "jump "
                                        + jump
                                        + " expected entry "
                                        + offset
                                        + " got "
                                        + run.node()
                                        + " "
                                        + run.tick(run.start())
                                        + " "
                                        + wire.real);
                        test.assertTrue(
                                wire.runs.getFirst().action() + 1 == run.action(),
                                "action restarted");
                        test.assertTrue(wire.apart() < .1, "feet diverged " + wire.apart());
                    });
            test.runAfterDelay(
                    23,
                    () -> {
                        double base = wire.way.getFirst().y;
                        double peak =
                                wire.way.stream().mapToDouble(p -> p.y - base).max().orElseThrow();
                        test.assertTrue(
                                offset == 0 ? peak > 0 && peak < .21 : peak > 1.2 && peak < 1.3,
                                "jump peak " + peak);
                        test.assertTrue(
                                wire.player.onGround() && wire.twin.onGround(), "did not land");
                    });
        }
        test.runAfterDelay(26, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ownerFollowsTheAcceptedStep(GameTestHelper test) {
        Line wire =
                lane(
                        test,
                        3,
                        (line, tick) -> {
                            if (tick == 10) line.tap();
                            if (tick == 12) line.twin.jumpFromGround();
                        });
        var player = wire.player;
        double z = player.getZ();
        OFFERS.put(player.getUUID(), 0);
        var target = test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 8.0));
        target.setNoGravity(true);
        test.assertTrue(Rolls.roll(player, 1, 0, 1), "roll refused");
        test.runAfterDelay(
                22,
                () -> {
                    test.assertTrue(
                            OFFERS.remove(player.getUUID()) == 1,
                            "stride payment " + target.position() + " " + wire.real);
                    test.assertTrue(
                            Math.abs(player.getZ() - z - 4.9) < .1 && wire.apart() < .1,
                            "trim diverged " + wire.real + " versus " + wire.way);
                });
        test.runAfterDelay(26, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void canceledRollOffersNoDash(GameTestHelper test) {
        Line line = lane(test, 3, (wire, tick) -> {});
        line.mute = true;
        var player = line.player;
        OFFERS.put(player.getUUID(), 0);
        test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 4.6));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        test.assertTrue(Rolls.roll(player, 1, 0, 1), "roll refused");
        test.runAfterDelay(
                3,
                () -> {
                    player.startUsingItem(InteractionHand.OFF_HAND);
                    test.assertFalse(Rolls.protects(player), "still protected");
                    player.stopUsingItem();
                });
        test.runAfterDelay(
                10,
                () -> {
                    player.setOnGround(true);
                    test.assertTrue(
                            Inbox.read(player, new InputMessage(1, InputMessage.Kind.PRESS, 0)),
                            "tap refused");
                });
        test.runAfterDelay(
                15,
                () -> {
                    test.assertTrue(OFFERS.remove(player.getUUID()) == 0, "spent canceled roll");
                    test.assertFalse(player.hurtMarked, "orphan dash");
                });
        test.runAfterDelay(26, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void trimReplacesStep(GameTestHelper test) {
        for (int x = 1; x <= 7; x += 2) {
            Line line = lane(test, x, (wire, tick) -> {});
            line.mute = true;
            var player = line.player;
            double z = player.getZ();
            if (x != 1) OFFERS.put(player.getUUID(), 0);
            if (x != 5) test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(x + .5, 2, 4.6));
            if (x == 7) {
                test.setBlock(x, 1, 2, Blocks.AIR);
                test.setBlock(x, 1, 3, Blocks.AIR);
            }
            test.assertTrue(Rolls.roll(player, 1, 0, 1), "roll refused");
            test.runAfterDelay(
                    10,
                    () -> {
                        player.setOnGround(true);
                        test.assertTrue(
                                Inbox.read(player, new InputMessage(1, InputMessage.Kind.PRESS, 0)),
                                "tap refused");
                    });
            int paid = x == 3 || x == 7 ? 1 : 0;
            int lane = x;
            test.runAfterDelay(
                    15,
                    () -> {
                        double distance = player.getZ() - z;
                        test.assertTrue(
                                lane == 7
                                        ? distance < 1.5
                                        : Math.abs(distance - (paid == 1 ? 1.5 : .75)) < .01,
                                "lane " + lane + " distance " + distance);
                        test.assertTrue(
                                OFFERS.getOrDefault(player.getUUID(), 0) == paid,
                                "stride payment " + lane);
                        OFFERS.remove(player.getUUID());
                        test.assertTrue(Staminas.get(player) == 75, "roll payment");
                        test.assertTrue(
                                !player.hurtMarked
                                        && player.getDeltaMovement().horizontalDistance() < .01,
                                "second writer");
                    });
        }
        test.runAfterDelay(26, test::succeed);
    }
}
