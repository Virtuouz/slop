package io.github.virtuouz.slop.tooltips.client;

import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.tooltips.api.TooltipDetails;
import io.github.virtuouz.slop.tooltips.api.TooltipGroup;

/** Only Core invokes this entrypoint. The renderer can also run on its own. */
public final class GearGroups {
    private GearGroups() {}

    public static void register() {
        TooltipLines.markWith(TooltipDetails::mark);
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
