package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.armor.impl.shell.Bonus;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.armor.impl.shell.TradeText;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * What everything somebody wears comes to, in the tooltip of a piece they wear: the weight, what
 * the materials do together, and the bonuses at work. Spells will join them (issue #316).
 */
final class Outfit {
    private static final String KEY = "tooltip.slop_armor.outfit";

    private Outfit() {}

    static boolean wears(Player player, ItemStack stack) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR
                    && player.getItemBySlot(slot) == stack) {
                return true;
            }
        }
        return false;
    }

    static void add(
            List<Component> lines,
            ItemStack stack,
            HolderLookup.Provider registries,
            @Nullable Player viewer,
            ArmorSettings settings) {
        if (viewer == null || stack.isEmpty() || !wears(viewer, stack)) {
            return;
        }
        List<Component> says = new ArrayList<>();
        WeightSettings weights = settings.config().weight();
        boolean weighs = settings.engine() && weights.enabled();
        List<Component> trade = TradeText.all(Shells.trade(viewer), settings.engine());
        if (!trade.isEmpty()) {
            says.add(
                    Component.translatable(
                            KEY + ".materials",
                            ComponentUtils.formatList(trade, Component.literal(", "))));
        }
        List<Component> bonuses =
                Shells.worn(viewer).entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .flatMap(worn ->
                                Shells.shell(registries, worn.getKey()).stream()
                                        .flatMap(shell -> shell.bonuses(worn.getValue()).stream()))
                        .map(Bonus::title)
                        .toList();
        if (!bonuses.isEmpty()) {
            says.add(
                    Component.translatable(
                            KEY + ".bonuses",
                            ComponentUtils.formatList(bonuses, Component.literal(", "))));
        }
        if (says.isEmpty() && !weighs) {
            return;
        }
        // On one line: without Slop Tooltips all of it has to fit on the screen.
        MutableComponent title =
                weighs
                        ? Component.translatable(
                                KEY + ".weight", Weight.worn(viewer, weights).title())
                        : Component.translatable(KEY);
        TooltipLines.detail(lines, Kind.SET, title.withStyle(ChatFormatting.GRAY));
        for (Component line : says) {
            TooltipLines.detail(
                    lines,
                    Kind.SET,
                    Component.literal(" ").append(line).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
