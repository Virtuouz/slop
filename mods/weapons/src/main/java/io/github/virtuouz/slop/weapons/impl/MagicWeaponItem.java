package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Casting items share the magic socket rules, including books without weapon parts. */
public class MagicWeaponItem extends Item {
    protected MagicWeaponItem(Properties properties) {
        super(properties);
    }

    public MagicWeaponItem(Properties properties, ResourceLocation rarity) {
        super(
                properties.component(
                        WeaponComponent.TYPE,
                        WeaponComponent.of(
                                WeaponData.PLAIN.rolled(
                                        Optional.of(rarity), List.of(), List.of()))));
    }

    @Override
    public void appendHoverText(
            ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        var registries = context.registries();
        if (registries == null) return;
        var rarity = Weapons.data(stack).rarity();
        GearTooltip.rarity(
                lines,
                rarity,
                rarity.flatMap(
                        id -> WeaponRegistries.get(registries, WeaponRegistries.RARITIES, id)),
                false);
        GemTooltip.add(lines, stack, registries, Network.viewer());
    }
}
