package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * A rolled weapon's name in the color of its rarity, so that vanilla's color for enchanted items
 * doesn't take over; the glint shows that. A name from the anvil stays as vanilla has it.
 */
public final class NameColor {
    private NameColor() {}

    public static Component of(
            Component name, ItemStack stack, HolderLookup.Provider registries) {
        if (!(stack.getItem() instanceof WeaponItem)
                || stack.has(DataComponents.CUSTOM_NAME)
                // A named weapon may bring a color of its own.
                || name.getStyle().getColor() != null) {
            return name;
        }
        return Weapons.data(stack)
                .rarity()
                .flatMap(id -> WeaponRegistries.get(registries, WeaponRegistries.RARITIES, id))
                .<Component>map(rarity ->
                        name.copy().withStyle(style -> style.withColor(rarity.color())))
                .orElse(name);
    }
}
