package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.weapons.impl.gem.Shade;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;

public final class StandaloneGameTest implements FabricGameTest {
    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void oldUseAndShadeWithoutCombat(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        var stack = new ItemStack(WeaponItems.SWORD);
        var data =
                new WeaponData(
                        0.5,
                        Optional.of(ResourceLocation.parse("slop_weapons:epic")),
                        Optional.of(ResourceLocation.parse("slop_weapons:iron")),
                        Optional.of(ResourceLocation.parse("slop_weapons:straight_blade")),
                        Optional.of(ResourceLocation.parse("slop_weapons:short_grip")),
                        List.of(
                                new RolledEffect(
                                        ResourceLocation.parse("slop_weapons_test:old_use"), 0.1)),
                        List.of(ResourceLocation.parse("slop_weapons:left_behind_shade")),
                        Optional.empty(),
                        1);
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
        player.setHealth(6);
        player.setOnGround(true);
        player.setItemInHand(InteractionHand.OFF_HAND, stack);
        Network.press(player, 2);
        helper.assertTrue(player.getHealth() == 6, "Off hand listened");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Network.press(player, 1);
        Network.press(player, 10);
        helper.assertTrue(
                player.getHealth() == 6 && Shade.state(player).isEmpty(), "Unknown slot acted");
        Network.press(player, 2);
        Network.press(player, 2);
        helper.assertTrue(
                player.getHealth() == 7 && Shade.state(player).isEmpty(), "Old use key or repeat");
        Network.press(player, 3);
        helper.assertTrue(Shade.state(player).isPresent(), "Shade cannot follow use");
        player.server.getPlayerList().remove(player);
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void aSwordNeverMines(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() - 1.5);
        player.setOnGround(true);
        ItemStack sword = new ItemStack(WeaponItems.SWORD);
        try {
            for (GameType mode : new GameType[] {GameType.SURVIVAL, GameType.CREATIVE}) {
                player.setGameMode(mode);
                player.setItemInHand(InteractionHand.MAIN_HAND, sword);
                helper.getLevel().setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
                for (var block :
                        new Block[] {Blocks.TALL_GRASS, Blocks.POPPY, Blocks.SNOW, Blocks.STONE}) {
                    if (block == Blocks.TALL_GRASS) {
                        DoublePlantBlock.placeAt(
                                helper.getLevel(),
                                block.defaultBlockState(),
                                pos,
                                Block.UPDATE_ALL);
                    } else {
                        helper.getLevel().setBlockAndUpdate(pos, block.defaultBlockState());
                    }
                    dig(player, pos, Action.START_DESTROY_BLOCK);
                    for (int t = 0; t < 120; t++) player.gameMode.tick();
                    dig(player, pos, Action.STOP_DESTROY_BLOCK);
                    helper.assertTrue(
                            helper.getLevel().getBlockState(pos).is(block),
                            mode + " sword broke " + block);
                    helper.assertFalse(
                            player.gameMode.destroyBlock(pos), "Direct break with sword");
                }
                helper.assertTrue(sword.getDamageValue() == 0, "Miss wore out sword");
                player.setItemInHand(
                        InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
                if (mode == GameType.SURVIVAL) {
                    ItemStack pick = player.getMainHandItem();
                    dig(player, pos, Action.START_DESTROY_BLOCK);
                    dig(player, pos, Action.STOP_DESTROY_BLOCK);
                    player.setItemInHand(InteractionHand.MAIN_HAND, sword);
                    player.gameMode.tick();
                    player.setItemInHand(InteractionHand.MAIN_HAND, pick);
                    for (int t = 0; t < 20; t++) player.gameMode.tick();
                    dig(player, pos, Action.STOP_DESTROY_BLOCK);
                    helper.assertTrue(
                            helper.getLevel().getBlockState(pos).is(Blocks.STONE),
                            "Old break survived weapon swap");
                }
                dig(player, pos, Action.START_DESTROY_BLOCK);
                if (mode == GameType.SURVIVAL) {
                    for (int t = 0; t < 20; t++) player.gameMode.tick();
                    dig(player, pos, Action.STOP_DESTROY_BLOCK);
                }
                helper.assertTrue(
                        helper.getLevel().isEmptyBlock(pos), mode + " pickaxe couldn't mine");
            }
        } finally {
            player.server.getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static void dig(ServerPlayer player, BlockPos pos, Action action) {
        player.gameMode.handleBlockBreakAction(
                pos, action, Direction.NORTH, player.level().getMaxBuildHeight(), 0);
    }
}
