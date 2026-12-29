package io.github.virtuouz.slop.weapons.client;

import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.core.client.ResultSlots;
import io.github.virtuouz.slop.weapons.impl.Enchanting;
import io.github.virtuouz.slop.weapons.impl.OtherTooltip;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;

/** Rarity and effects under the name of vanilla's and other mods' weapons. */
final class OtherTooltips {
    private OtherTooltips() {}

    static void register() {
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            if (context.registries() != null && !lines.isEmpty()) {
                if (TooltipLines.grouped()) Enchanting.summary(lines, stack, context.registries());
                lines.addAll(
                        1, OtherTooltip.lines(stack, context.registries(), ResultSlots.of(stack)));
            }
        });
    }
}
