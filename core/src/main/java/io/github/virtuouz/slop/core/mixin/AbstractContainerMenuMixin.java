package io.github.virtuouz.slop.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.core.impl.gear.GearDraws;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Shift-clicking moves a copy of a result before anything hears that it was taken, so the draw has
 * to come first. In every menu, so other mods' tables with vanilla's result slots count too.
 */
@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuMixin {
    @WrapOperation(
            method = "doClick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/inventory/AbstractContainerMenu;quickMoveStack(Lnet/minecraft/world/entity/player/Player;I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack slopCore$draw(
            AbstractContainerMenu menu, Player player, int index, Operation<ItemStack> original) {
        Slot slot = menu.getSlot(index);
        // Only if it will move: what stays in the slot could be swapped for another try.
        if (player.getInventory().getFreeSlot() >= 0) {
            GearDraws.taken(
                    player,
                    slot,
                    slot.getItem(),
                    slot instanceof ResultSlot
                            ? ((ResultSlotAccessor) slot).slopCore$grid().getItems()
                            : List.of());
        }
        return original.call(menu, player, index);
    }
}
