package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TestArmor.NETHERITE;
import static io.github.virtuouz.slop.armor.test.TestArmor.SLOTS;
import static io.github.virtuouz.slop.armor.test.TestArmor.near;
import static io.github.virtuouz.slop.armor.test.TestArmor.withPlayer;

import io.github.virtuouz.slop.armor.impl.ArmorTooltip;
import io.github.virtuouz.slop.armor.impl.Weight;
import io.github.virtuouz.slop.armor.impl.WeightSettings;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** How heavy armor is, and that it matters to nobody without Slop Combat. */
public final class WeightAloneGameTest implements FabricGameTest {
    private static final Item L = Items.LEATHER_CHESTPLATE;
    private static final Item H = Items.IRON_CHESTPLATE;
    private static final Item M = Items.NETHERITE_CHESTPLATE;
    private static final Item NONE = Items.AIR;

    @GameTest(template = EMPTY_STRUCTURE)
    public void unlistedArmorIsMedium(GameTestHelper helper) {
        for (Item item :
                List.of(
                        TestArmor.shell,
                        Items.DIAMOND_CHESTPLATE,
                        Items.GOLDEN_BOOTS,
                        Items.TURTLE_HELMET,
                        Items.ELYTRA,
                        Items.CARVED_PUMPKIN,
                        Items.AIR)) {
            helper.assertTrue(Weight.of(new ItemStack(item)) == Weight.MEDIUM, "Weight: " + item);
        }
        for (Item item : NETHERITE) {
            helper.assertTrue(Weight.of(new ItemStack(item)) == Weight.MEDIUM, "Weight: " + item);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theWornPiecesTogetherDecide(GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    check(helper, player, Weight.MEDIUM, NONE, NONE, NONE, NONE);
                    check(helper, player, Weight.LIGHT, L, L, L, L);
                    check(helper, player, Weight.LIGHT, L, L, L, M);
                    check(helper, player, Weight.LIGHT, L, NONE, L, L);
                    check(helper, player, Weight.MEDIUM, L, L, L, H);
                    check(helper, player, Weight.MEDIUM, L, L, M, M);
                    check(helper, player, Weight.MEDIUM, L, L, H, H);
                    check(helper, player, Weight.MEDIUM, H, H, H, L);
                    check(helper, player, Weight.HEAVY, H, H, H, M);
                    check(helper, player, Weight.HEAVY, H, H, H, H);
                });
        helper.succeed();
    }

    private static void check(
            GameTestHelper helper, ServerPlayer player, Weight wanted, Item... worn) {
        for (int i = 0; i < 4; i++) {
            player.setItemSlot(SLOTS.get(i), new ItemStack(worn[i]));
        }
        Weight found = Weight.worn(player, WeightSettings.DEFAULT);
        helper.assertTrue(found == wanted, List.of(worn) + " is " + found);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
    public void withoutTheEngineNothingChangesOrIsShown(GameTestHelper helper) {
        helper.assertFalse(CombatSignals.isActive(), "Slop Combat is here");
        @SuppressWarnings("removal")
        var player = helper.makeMockServerPlayerInLevel();
        List<Item> iron =
                List.of(
                        Items.IRON_HELMET,
                        Items.IRON_CHESTPLATE,
                        Items.IRON_LEGGINGS,
                        Items.IRON_BOOTS);
        for (int i = 0; i < 4; i++) {
            ItemStack piece = new ItemStack(iron.get(i));
            player.setItemSlot(SLOTS.get(i), piece);
            helper.assertTrue(
                    ArmorTooltip.lines(piece, helper.getLevel().registryAccess(), Optional.empty())
                            .isEmpty(),
                    "The weight is shown");
        }
        helper.assertTrue(
                Weight.worn(player, WeightSettings.DEFAULT) == Weight.HEAVY, "Iron isn't heavy");
        helper.runAfterDelay(
                5,
                () -> {
                    player.doTick();
                    near(helper, player.getAttributeValue(Attributes.ARMOR), 15, "Armor");
                    near(
                            helper,
                            player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),
                            0,
                            "Knockback resistance");
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
    }
}
