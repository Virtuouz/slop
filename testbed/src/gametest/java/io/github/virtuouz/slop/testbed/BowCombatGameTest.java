package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Stamina;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import java.util.List;
import java.util.Optional;
import java.util.function.IntSupplier;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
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

    /** The first draw after a roll is quicker, the next one is not, and waiting loses it. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theBlackHornIsQuickAfterARoll(GameTestHelper helper) {
        Wearer archer = Wearer.join(helper, Wearer.LIGHT);
        ServerPlayer player = archer.player();
        var id = ResourceLocation.fromNamespaceAndPath("slop_weapons", "horn_limbs");
        ItemStack bow = new ItemStack(WeaponItems.SHORT_BOW);
        bow.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                0,
                                Optional.empty(),
                                Optional.of(
                                        ResourceLocation.fromNamespaceAndPath(
                                                "slop_weapons", "iron")),
                                Optional.of(id),
                                Optional.of(
                                        ResourceLocation.fromNamespaceAndPath(
                                                "slop_weapons", "bow_grip")),
                                List.of(),
                                List.of(),
                                Optional.empty(),
                                WeaponData.VERSION)));
        player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW, 4));
        var draw = (DrawnBow) bow.getItem();
        IntSupplier ticks = () -> draw.drawTicks(bow, player.registryAccess());
        player.setOnGround(true);
        helper.assertTrue(ticks.getAsInt() == 18, "Usually " + ticks.getAsInt());
        helper.assertTrue(Rolls.roll(player, 1, 0, 1), "Can't roll");
        player.doTick();
        helper.runAfterDelay(
                12,
                () -> {
                    helper.assertTrue(ticks.getAsInt() == 12, "After a roll " + ticks.getAsInt());
                    bow.use(player.level(), player, InteractionHand.MAIN_HAND);
                    for (int i = 0; i < 12; i++) player.doTick();
                    player.releaseUsingItem();
                    helper.assertTrue(
                            player.getOffhandItem().getCount() == 3 && ticks.getAsInt() == 18,
                            "The second takes " + ticks.getAsInt());
                });
        helper.runAfterDelay(
                50,
                () -> {
                    player.setOnGround(true);
                    helper.assertTrue(Rolls.roll(player, 2, 0, 1), "Can't roll again");
                    player.doTick();
                });
        helper.runAfterDelay(
                62,
                () -> {
                    helper.assertTrue(ticks.getAsInt() == 12, "The second roll");
                    for (int i = 0; i < 41; i++) {
                        player.tickCount++;
                        player.doTick();
                    }
                    helper.assertTrue(ticks.getAsInt() == 18, "It waits for ever");
                    archer.leave();
                    helper.succeed();
                });
    }
}
