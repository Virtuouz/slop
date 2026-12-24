package io.github.virtuouz.slop.weapons.client;

import io.github.virtuouz.slop.weapons.impl.OtherTooltip;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Rarity and effects under the name of vanilla's and other mods' weapons. */
final class OtherTooltips {
    private OtherTooltips() {}

    static void register() {
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            if (context.registries() != null && !lines.isEmpty()) {
                lines.addAll(1, OtherTooltip.lines(stack, context.registries(), where(stack)));
            }
        });
    }

    private static OtherTooltip.Result where(ItemStack stack) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            for (Slot slot : player.containerMenu.slots) {
                if (slot.getItem() == stack) {
                    return slot instanceof ResultSlot
                            ? OtherTooltip.Result.CRAFTED
                            : slot instanceof MerchantResultSlot
                                    ? OtherTooltip.Result.TRADED
                                    : OtherTooltip.Result.NONE;
                }
            }
        }
        return OtherTooltip.Result.NONE;
    }
}
