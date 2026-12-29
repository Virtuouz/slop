package io.github.virtuouz.slop.combat.test;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;

/**
 * A diamond sword that still fights with swings, as every sword did before swords got their moves:
 * its moveset is the sword's of then. The tests of the swings go on with it, as axes, daggers,
 * hammers and pairs still swing.
 */
public final class SwingingSword implements ModInitializer {
    private static Item item;

    @Override
    public void onInitialize() {
        item =
                Registry.register(
                        BuiltInRegistries.ITEM,
                        ResourceLocation.parse("slop_combat_test:swinging_sword"),
                        new SwordItem(
                                Tiers.DIAMOND,
                                new Item.Properties()
                                        .attributes(
                                                SwordItem.createAttributes(
                                                        Tiers.DIAMOND, 3, -2.4F))));
    }

    static ItemStack stack() {
        return new ItemStack(item);
    }
}
