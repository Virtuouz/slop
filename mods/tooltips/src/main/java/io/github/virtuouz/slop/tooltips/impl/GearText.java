package io.github.virtuouz.slop.tooltips.impl;

import io.github.virtuouz.slop.tooltips.api.TooltipGroup;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantment;

/** Pick up vanilla's contributions only on items that asked for groups. */
public final class GearText {
    private GearText() {}

    public static void include(ItemStack stack, List<Component> lines) {
        if (lines.stream()
                .skip(1)
                .noneMatch(line -> GroupedLine.of(line.getVisualOrderText()) != null)) return;
        Set<Component> enchantments = new HashSet<>();
        stack.getEnchantments()
                .entrySet()
                .forEach(entry ->
                        enchantments.add(
                                Enchantment.getFullname(entry.getKey(), entry.getIntValue())));
        List<Component> lore =
                stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).styledLines();
        for (int i = 1; i < lines.size(); i++) {
            Component line = lines.get(i);
            if (GroupedLine.of(line.getVisualOrderText()) != null) continue;
            if (lore.contains(line)) {
                lines.set(i, TooltipGroup.FLAVOR.line(line, 0, false));
            } else if (enchantments.contains(line)) {
                lines.set(i, TooltipGroup.ENCHANTMENT.line(line, 0, false));
            } else if (line.getContents() instanceof TranslatableContents text) {
                String key = text.getKey();
                if (key.equals("item.minecraft.smithing_template.upgrade")
                        && stack.has(DataComponents.TRIM)
                        && i + 2 < lines.size()) {
                    lines.remove(i);
                    Component pattern = lines.remove(i);
                    lines.set(
                            i,
                            TooltipGroup.TRIM.line(
                                    pattern.copy().append(" ·").append(lines.get(i)), -1, false));
                } else if (stack.getItem() instanceof ArmorItem armor
                        && key.equals(
                                "item.modifiers."
                                        + EquipmentSlotGroup.bySlot(armor.getEquipmentSlot())
                                                .getSerializedName())) {
                    lines.remove(i);
                    if (i > 1 && lines.get(i - 1).getString().isEmpty()) lines.remove(--i);
                    i--;
                } else if (key.startsWith("attribute.modifier.")) {
                    lines.set(i, TooltipGroup.STATS.line(line, 1, false));
                }
            }
        }
    }
}
