package io.github.virtuouz.slop.core.client;

import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.tooltips.api.TooltipDetails;
import io.github.virtuouz.slop.tooltips.api.TooltipGroup;

/** Loaded only with Slop Tooltips. Keep the server and gear mods independent of the renderer. */
final class GearGroups {
    private GearGroups() {}

    static void register(boolean groups) {
        TooltipLines.markWith(TooltipDetails::mark);
        if (!groups) return;
        TooltipLines.groupWith((kind, text, detail) -> {
            TooltipGroup group =
                    switch (kind) {
                        case RARITY -> TooltipGroup.RARITY;
                        case STATS -> TooltipGroup.STATS;
                        case PARTS -> TooltipGroup.PARTS;
                        case EFFECT -> TooltipGroup.EFFECT;
                        case GEM -> TooltipGroup.GEM;
                        case ENCHANTMENT -> TooltipGroup.ENCHANTMENT;
                        case ABILITY -> TooltipGroup.ABILITY;
                        case SET -> TooltipGroup.SET;
                        case TRIM -> TooltipGroup.TRIM;
                        case FLAVOR -> TooltipGroup.FLAVOR;
                    };
            return group.line(text, 0, detail);
        });
    }
}
