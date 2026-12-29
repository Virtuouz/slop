package io.github.virtuouz.slop.core.client.trait;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.impl.trait.Metals;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/** What the metals of an item gain and cost, in one line each. */
public final class TraitTooltip {
    private TraitTooltip() {}

    public static void register() {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            var level = Minecraft.getInstance().level;
            if (level != null) {
                add(lines, stack, level.registryAccess());
            }
        });
    }

    private static void add(
            List<Component> lines, ItemStack stack, HolderLookup.Provider registries) {
        Map<ResourceLocation, Double> metals = new TreeMap<>(Metals.of(stack, registries));
        metals.forEach((id, share) -> {
            if (Metals.trait(registries, id).isEmpty()) {
                return;
            }
            String key = id.toLanguageKey("trait");
            line(lines, text(key, "gain", stack), share, ChatFormatting.DARK_GREEN);
            line(lines, text(key, "price", stack), share, ChatFormatting.DARK_RED);
        });
    }

    /** Armor, and a game without Slop Combat, may have texts of their own. */
    private static String text(String key, String end, ItemStack stack) {
        String side = stack.getItem() instanceof ArmorItem ? key + ".armor" : key;
        String alone = side + ".alone." + end;
        if (!CombatSignals.isActive() && I18n.exists(alone)) {
            return alone;
        }
        String own = side + "." + end;
        return I18n.exists(own) ? own : key + "." + end;
    }

    private static void line(
            List<Component> lines, String key, double share, ChatFormatting color) {
        MutableComponent text = Component.translatable(key);
        if (text.getString().isEmpty()) {
            return;
        }
        if (share < 0.999) {
            // Only the blade or the handle is of it.
            text =
                    Component.translatable(
                            "tooltip.slop_core.trait.part", text, Math.round(share * 100));
        }
        // Not folded away as a detail: nobody should learn the price from fighting.
        lines.add(text.withStyle(color));
    }
}
