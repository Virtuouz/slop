package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Stamina;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class BowCombatGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void aRollDropsTheDrawAndAQuickShotCostsNothing(GameTestHelper helper) {
        Wearer archer = Wearer.join(helper, Wearer.LIGHT);
        var player = archer.player();
        var bow = new ItemStack(WeaponItems.SHORT_BOW);
        var arrows = new ItemStack(Items.ARROW, 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        player.setItemInHand(InteractionHand.OFF_HAND, arrows);
        helper.assertTrue(Movesets.of(player.registryAccess(), bow).isEmpty(), "Bow swings");
        bow.use(player.level(), player, InteractionHand.MAIN_HAND);
        for (int i = 0; i < 12; i++) player.doTick();
        player.setOnGround(true);
        helper.assertTrue(
                player.isUsingItem() && Rolls.roll(player, 1, 0, 1), "Can't roll from draw");
        player.releaseUsingItem();
        bow.use(player.level(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(
                arrows.getCount() == 4 && !player.isUsingItem(), "Fired or drew while rolling");
        helper.runAfterDelay(
                9,
                () -> {
                    double stamina = Stamina.get(player);
                    bow.use(player.level(), player, InteractionHand.MAIN_HAND);
                    for (int i = 0; i < 10; i++) player.doTick();
                    player.releaseUsingItem();
                    helper.assertTrue(
                            arrows.getCount() == 3 && Stamina.get(player) == stamina,
                            "Quick shot out of roll");
                    bow.use(player.level(), player, InteractionHand.MAIN_HAND);
                    for (int i = 0; i < 20; i++) player.doTick();
                    helper.assertTrue(Stamina.spend(player, stamina - 2), "Spend");
                });
        helper.runAfterDelay(
                10,
                () ->
                        helper.assertTrue(
                                Stamina.get(player) == 1 && player.isUsingItem(),
                                "Hold costs one"));
        helper.runAfterDelay(
                13,
                () -> {
                    helper.assertTrue(
                            Stamina.get(player) == 0
                                    && !player.isUsingItem()
                                    && arrows.getCount() == 3,
                            "Exhaustion");
                    archer.leave();
                    helper.succeed();
                });
    }
}
