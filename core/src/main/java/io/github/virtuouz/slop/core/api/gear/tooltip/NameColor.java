package io.github.virtuouz.slop.core.api.gear.tooltip;

import io.github.virtuouz.slop.core.impl.gear.GearMods;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Rolled gear's name in the color of its rarity, so that vanilla's color for enchanted items
 * doesn't take over; the glint shows that. A name from the anvil stays as vanilla has it. The color
 * comes from {@link io.github.virtuouz.slop.core.api.gear.GearMod#nameColor}.
 */
public final class NameColor {
    private NameColor() {}

    public static Component of(Component name, ItemStack stack, HolderLookup.Provider registries) {
        if (GearMods.all().isEmpty()
                || stack.has(DataComponents.CUSTOM_NAME)
                // A named piece may bring a color of its own.
                || name.getStyle().getColor() != null) {
            return name;
        }
        return GearMods.all().stream()
                .map(mod -> mod.nameColor(stack, registries))
                .flatMap(Optional::stream)
                .findFirst()
                .<Component>map(color -> name.copy().withStyle(style -> style.withColor(color)))
                .orElse(name);
    }
}
