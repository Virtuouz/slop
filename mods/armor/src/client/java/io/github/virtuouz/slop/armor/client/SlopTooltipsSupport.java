package io.github.virtuouz.slop.armor.client;

import io.github.virtuouz.slop.armor.impl.ArmorTooltip;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.tooltips.api.TooltipDetails;
import io.github.virtuouz.slop.tooltips.client.api.TooltipStyles;

/**
 * What Slop Armor asks of Slop Tooltips: folded details and a frame for rolled armor. Only load
 * this class if that mod is there.
 */
final class SlopTooltipsSupport {
    private SlopTooltipsSupport() {}

    static void register() {
        TooltipLines.markWith(TooltipDetails::mark);
        TooltipStyles.choose(stack ->
                ArmorTooltip.frames(stack).stream()
                        .filter(TooltipStyles::exists)
                        .findFirst()
                        .orElse(null));
    }
}
