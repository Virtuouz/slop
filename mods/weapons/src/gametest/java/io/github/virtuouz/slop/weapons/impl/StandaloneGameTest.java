package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.weapons.impl.gem.Shade;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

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
}
