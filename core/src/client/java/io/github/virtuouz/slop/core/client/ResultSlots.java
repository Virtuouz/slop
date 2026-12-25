package io.github.virtuouz.slop.core.client;

import io.github.virtuouz.slop.core.api.gear.GearSource;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** For tooltips of items that may still get a roll when they are taken. */
public final class ResultSlots {
    private ResultSlots() {}

    /**
     * {@link GearSource#CRAFTED} or {@link GearSource#TRADE} if this very stack lies in the result
     * slot of a crafting grid or a trade.
     */
    public static Optional<GearSource> of(ItemStack stack) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            for (Slot slot : player.containerMenu.slots) {
                if (slot.getItem() == stack) {
                    return slot instanceof ResultSlot
                            ? Optional.of(GearSource.CRAFTED)
                            : slot instanceof MerchantResultSlot
                                    ? Optional.of(GearSource.TRADE)
                                    : Optional.empty();
                }
            }
        }
        return Optional.empty();
    }
}
