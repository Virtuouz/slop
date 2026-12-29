package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.occupations.SlopOccupations;
import io.github.virtuouz.slop.occupations.skill.Alarm;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;

public final class ScoutGameTest implements FabricGameTest {
    private static final BlockPos LEVER = new BlockPos(6, 0, 2);
    private static final Vec3 START = new Vec3(1.5, 0, 2.5);
    private static final Vec3 VISITOR = new Vec3(4, 0, 1.5);

    private static Mob scout(GameTestHelper helper) {
        TestMobs.walls(helper, 4);
        helper.setBlock(
                LEVER,
                Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        var id = SlopOccupations.id("scout");
        helper.assertTrue(OccupationFiles.get(id).orElseThrow().weight() == 0, "Random scout");
        Mob mob = TestMobs.with(helper, EntityType.PIGLIN, id, START);
        mob.getRandom().setSeed(631);
        helper.assertTrue(mob.getMainHandItem().is(Items.GOAT_HORN), "Missing horn");
        helper.assertTrue(Alarm.assign(mob, helper.absolutePos(LEVER)), "No post");
        return mob;
    }

    private static boolean powered(GameTestHelper helper) {
        return helper.getBlockState(LEVER).getValue(LeverBlock.POWERED);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "scout_watch", timeoutTicks = 180)
    public void watchesThenRunsAndSoundsOnce(GameTestHelper helper) {
        Party party = new Party(helper);
        var player = party.join(VISITOR);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        Mob scout = scout(helper);
        helper.runAtTickTime(
                30,
                () -> {
                    helper.assertTrue(
                            scout.position().distanceTo(helper.absoluteVec(START)) < 0.6,
                            "Ignored gold");
                    helper.assertTrue(player.getHealth() == 20, "Scout fought");
                    player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                });
        helper.runAtTickTime(
                42,
                () -> {
                    helper.assertTrue(
                            scout.isSprinting() && !powered(helper), "No run before the alarm");
                    party.close();
                    TestMobs.reload(helper, scout);
                });
        helper.runAtTickTime(
                110,
                () -> {
                    helper.assertTrue(powered(helper), "Lost sighting on reload");
                    helper.setBlock(
                            LEVER, helper.getBlockState(LEVER).setValue(LeverBlock.POWERED, false));
                    party.join(VISITOR);
                });
        helper.runAtTickTime(
                165,
                () -> {
                    helper.assertTrue(!powered(helper), "Second alarm");
                    party.close();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "scout_cover", timeoutTicks = 170)
    public void cannotSeeThroughStoneOrKeepAnOldPost(GameTestHelper helper) {
        Party party = new Party(helper);
        var player = party.join(VISITOR);
        for (int z = 1; z <= 6; z++) {
            for (int y = 0; y <= 2; y++) helper.setBlock(2, y, z, Blocks.STONE);
        }
        Piglin scout = (Piglin) scout(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT));
        scout.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(
                player.getMainHandItem().is(Items.GOLD_INGOT), "Took gold while on watch");
        helper.runAtTickTime(
                30,
                () -> {
                    party.close();
                    for (int y = 0; y <= 2; y++) helper.setBlock(2, y, 2, Blocks.AIR);
                });
        helper.runAtTickTime(
                95,
                () -> {
                    helper.assertTrue(
                            !powered(helper)
                                    && scout.position().distanceTo(helper.absoluteVec(START)) < 0.6,
                            "Saw through stone");
                    Occupied.take(scout);
                    helper.assertTrue(!Alarm.watching(scout), "Still on watch");
                    Occupied.give(scout, SlopOccupations.id("scout"));
                    party.join(VISITOR);
                });
        helper.runAtTickTime(
                155,
                () -> {
                    helper.assertTrue(!powered(helper), "Used a former assignment");
                    party.close();
                    helper.succeed();
                });
    }

    private static Hoglin pen(GameTestHelper helper) {
        for (int x = 1; x <= 6; x++) {
            if (x == 3 || x == 4) {
                helper.setBlock(x, 0, 4, Blocks.CRIMSON_FENCE_GATE);
                helper.setBlock(
                        x,
                        0,
                        3,
                        Blocks.REPEATER
                                .defaultBlockState()
                                .setValue(RepeaterBlock.FACING, Direction.NORTH));
            } else helper.setBlock(x, 0, 4, Blocks.CRIMSON_FENCE);
        }
        for (int x = 3; x <= 5; x++) helper.setBlock(x, 0, 2, Blocks.REDSTONE_WIRE);
        Hoglin hoglin = TestMobs.plain(helper, EntityType.HOGLIN, new Vec3(4, 0, 6));
        hoglin.setImmuneToZombification(true);
        hoglin.getRandom().setSeed(631);
        return hoglin;
    }

    private static void gates(GameTestHelper helper, boolean open) {
        for (int x = 3; x <= 4; x++)
            helper.assertTrue(
                    helper.getBlockState(new BlockPos(x, 0, 4)).getValue(FenceGateBlock.OPEN)
                            == open,
                    "Wrong gate state at " + x);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "scout_release", timeoutTicks = 200)
    public void hornReleasesTheHoglin(GameTestHelper helper) {
        Party party = new Party(helper);
        party.join(VISITOR);
        Mob scout = scout(helper);
        Hoglin hoglin = pen(helper);
        helper.runAtTickTime(
                30,
                () -> {
                    gates(helper, false);
                    helper.assertTrue(!powered(helper), "No time to stop the scout");
                });
        helper.succeedWhen(() -> {
            helper.assertTrue(powered(helper), "No alarm at " + scout.blockPosition());
            gates(helper, true);
            helper.assertTrue(
                    hoglin.isAlive()
                            && hoglin.getZ() < helper.absolutePos(new BlockPos(3, 0, 4)).getZ(),
                    "Hoglin still penned");
            party.close();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "scout_stop", timeoutTicks = 150)
    public void killingTheRunnerKeepsThePenShut(GameTestHelper helper) {
        Party party = new Party(helper);
        party.join(VISITOR);
        Mob scout = scout(helper);
        Hoglin hoglin = pen(helper);
        helper.runAtTickTime(
                13,
                () -> {
                    helper.assertTrue(
                            scout.isSprinting()
                                    && scout.distanceToSqr(helper.absoluteVec(START)) > 0.5,
                            "Never ran");
                    scout.kill();
                });
        helper.runAtTickTime(
                120,
                () -> {
                    helper.assertTrue(!powered(helper), "Dead scout sounded horn");
                    gates(helper, false);
                    helper.assertTrue(
                            hoglin.isAlive()
                                    && hoglin.getZ()
                                            >= helper.absolutePos(new BlockPos(3, 0, 5)).getZ(),
                            "Hoglin escaped");
                    party.close();
                    helper.succeed();
                });
    }
}
