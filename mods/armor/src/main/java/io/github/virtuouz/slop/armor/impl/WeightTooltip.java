package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.core.api.combat.ArmorWeight;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines.Kind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** What the tooltip says about a piece's weight. Without a combat engine that is nothing. */
final class WeightTooltip {
    private static final String KEY = "tooltip.slop_armor.weight";

    private WeightTooltip() {}

    static void add(
            List<Component> lines,
            ItemStack stack,
            @Nullable Player viewer,
            ArmorSettings settings) {
        WeightSettings weights = settings.config().weight();
        Weight weight = Weight.of(stack);
        if (!settings.engine()
                || !weights.enabled()
                || weight == Weight.MEDIUM && Armor.slot(stack).isEmpty()) {
            return;
        }
        TooltipLines.title(
                lines,
                Kind.PARTS,
                Component.translatable(KEY, weight.title()).withStyle(ChatFormatting.GRAY));
        List<Component> changes = changes(weight.changes(weights));
        // Medium changes nothing, and with such settings neither do the others.
        String key = KEY + "." + (changes.isEmpty() ? Weight.MEDIUM : weight).key();
        detail(
                lines,
                changes.isEmpty()
                        ? Component.translatable(key)
                        : Component.translatable(
                                key,
                                weights.pieces(),
                                ComponentUtils.formatList(changes, Component.literal(", "))));
        // On a worn piece the summary of the outfit says it.
        if (viewer != null && !Outfit.wears(viewer, stack)) {
            detail(
                    lines,
                    Component.translatable(KEY + ".worn", Weight.worn(viewer, weights).title()));
        }
    }

    private static void detail(List<Component> lines, MutableComponent line) {
        TooltipLines.detail(lines, Kind.PARTS, line.withStyle(ChatFormatting.DARK_GRAY));
    }

    private static List<Component> changes(ArmorWeight weight) {
        List<Component> changes = new ArrayList<>();
        change(changes, "roll_cost", weight.rollCost() - 1);
        change(changes, "stamina_delay", weight.staminaDelay() - 1);
        change(changes, "block_leak", weight.blockLeak() - 1);
        change(changes, "block_cost", weight.blockCost() - 1);
        change(changes, "knockback", weight.knockbackResistance());
        change(changes, "armor", weight.armor() - 1);
        return changes;
    }

    private static void change(List<Component> changes, String name, double part) {
        long percent = Math.round(Math.abs(part) * 100);
        if (percent > 0) {
            changes.add(
                    Component.translatable(
                            KEY + "." + name + (part < 0 ? ".less" : ".more"), percent));
        }
    }
}
