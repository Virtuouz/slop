package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.gear.score.GearWorth;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** Vanilla's gear, with no gear mod that knows better. */
public final class GearWorthGameTest implements FabricGameTest {
    private static final Item[] DIAMOND = {
        Items.DIAMOND_SWORD,
        Items.DIAMOND_HELMET,
        Items.DIAMOND_CHESTPLATE,
        Items.DIAMOND_LEGGINGS,
        Items.DIAMOND_BOOTS
    };
    private static final Item[] IRON = {
        Items.IRON_SWORD,
        Items.IRON_HELMET,
        Items.IRON_CHESTPLATE,
        Items.IRON_LEGGINGS,
        Items.IRON_BOOTS
    };

    private static List<ItemStack> stacks(Item... items) {
        List<ItemStack> stacks = new ArrayList<>();
        for (Item item : items) {
            stacks.add(new ItemStack(item));
        }
        return stacks;
    }

    private static void near(GameTestHelper helper, String what, double value, double expected) {
        helper.assertTrue(Math.abs(value - expected) < 0.01, what + ": " + value);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSetIsJudgedFromAnyListOfItems(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        double mark = GearWorth.diamondSet(registries);
        // Among other things, and more than one of a kind: the best of each counts.
        List<ItemStack> grave = stacks(DIAMOND);
        grave.addAll(stacks(IRON));
        grave.addAll(stacks(Items.DIRT, Items.DIAMOND, Items.DIAMOND_PICKAXE, Items.ELYTRA));
        near(helper, "Diamond", GearWorth.set(grave, registries), mark);
        near(helper, "Iron", GearWorth.set(stacks(IRON), registries), 100);
        near(helper, "Nothing", GearWorth.set(List.of(), registries), 40);
        near(
                helper,
                "One sword",
                GearWorth.set(stacks(Items.DIAMOND_SWORD), registries),
                0.4 * 116.6667 + 0.6 * 40);
        near(
                helper,
                "A piece is no weapon",
                GearWorth.set(stacks(Items.DIAMOND_CHESTPLATE), registries),
                0.4 * 40 + 0.6 * (3 * 40 + 117) / 4);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void enchantmentsCountOnlyWithPointsForThem(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        var enchantments = registries.registryOrThrow(Registries.ENCHANTMENT);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(enchantments.getHolderOrThrow(Enchantments.SHARPNESS), 5);
        sword.enchant(enchantments.getHolderOrThrow(Enchantments.VANISHING_CURSE), 1);
        near(helper, "Without", GearWorth.of(sword, registries).orElseThrow(), 100);
        near(helper, "None given", GearWorth.of(sword, registries, null).orElseThrow(), 100);
        // No tag holds it here, so it gets the points of any other.
        var points = new GearWorth.Enchantments(20, 7, 30, EnchantmentTags.CURSE);
        near(helper, "With", GearWorth.of(sword, registries, points).orElseThrow(), 107);
        var strong = new GearWorth.Enchantments(20, 7, 12, EnchantmentTags.TREASURE);
        near(helper, "At most", GearWorth.of(sword, registries, strong).orElseThrow(), 107);
        helper.assertTrue(
                GearWorth.of(new ItemStack(Items.DIAMOND_PICKAXE), registries).isEmpty(), "A tool");
        helper.succeed();
    }
}
