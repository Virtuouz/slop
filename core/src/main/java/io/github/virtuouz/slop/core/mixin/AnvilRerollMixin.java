package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.impl.gear.AnvilRerolls;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The re-roll of gear: offered, paid for and rolled as it is taken. */
@Mixin(AnvilMenu.class)
public abstract class AnvilRerollMixin extends ItemCombinerMenu {
    @Shadow @Final private DataSlot cost;
    @Shadow private int repairItemCountCost;
    @Shadow private String itemName;

    private AnvilRerollMixin(
            MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access) {
        super(type, id, inventory, access);
    }

    // Every return: vanilla leaves early for an item it doesn't know what to do with.
    @Inject(method = "createResult", at = @At("RETURN"))
    private void slopCore$offer(CallbackInfo callback) {
        AnvilRerolls.offer(player, getSlot(0).getItem(), getSlot(1).getItem(), itemName)
                .ifPresent(offer -> {
                    repairItemCountCost = offer.materials();
                    cost.set(offer.levels());
                    getSlot(2).set(offer.preview());
                    broadcastChanges();
                });
    }

    // Vanilla refuses a free result, and doesn't look at the material again.
    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void slopCore$mayTake(
            Player taker, boolean hasStack, CallbackInfoReturnable<Boolean> callback) {
        AnvilRerolls.pending(getSlot(2).getItem())
                .ifPresent(reroll ->
                        callback.setReturnValue(
                                reroll.paid(getSlot(1).getItem(), repairItemCountCost)
                                        && (taker.hasInfiniteMaterials()
                                                || taker.experienceLevel >= cost.get())));
    }

    // The roll: only now, with the item on its way to the player.
    @Inject(method = "onTake", at = @At("HEAD"))
    private void slopCore$roll(Player taker, ItemStack taken, CallbackInfo callback) {
        AnvilRerolls.reveal(taker, taken);
    }
}
