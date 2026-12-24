package io.github.virtuouz.slop.weapons.client;

import io.github.virtuouz.slop.tooltips.api.TooltipDetails;
import io.github.virtuouz.slop.tooltips.client.api.TooltipStyles;
import io.github.virtuouz.slop.weapons.impl.Details;
import io.github.virtuouz.slop.weapons.impl.TooltipFrames;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * What Slop Weapons asks of Slop Tooltips: folded details and a frame for rolled weapons. Only load
 * this class if that mod is there.
 */
final class SlopTooltipsSupport {
    private SlopTooltipsSupport() {}

    static void register() {
        Details.markWith(TooltipDetails::mark);
        TooltipStyles.choose(SlopTooltipsSupport::frame);
    }

    private static ResourceLocation frame(ItemStack stack) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return null;
        }
        return TooltipFrames.of(stack, level.registryAccess()).stream()
                .filter(TooltipStyles::exists)
                .findFirst()
                .orElse(null);
    }
}
