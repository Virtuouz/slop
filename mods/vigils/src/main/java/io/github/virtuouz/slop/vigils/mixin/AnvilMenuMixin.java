package io.github.virtuouz.slop.vigils.mixin;

import io.github.virtuouz.slop.vigils.obol.Obol;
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

/** Silver and an ender pearl become a coin. It costs no levels, and only what it takes. */
@Mixin(AnvilMenu.class)
abstract class AnvilMenuMixin extends ItemCombinerMenu {
    @Shadow @Final private DataSlot cost;

    private AnvilMenuMixin(
            MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access) {
        super(type, id, inventory, access);
    }

    private boolean slopVigils$isCoin() {
        return Obol.isMadeOf(inputSlots.getItem(0), inputSlots.getItem(1));
    }

    @Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
    private void slopVigils$offer(CallbackInfo callback) {
        if (!slopVigils$isCoin()) {
            return;
        }
        callback.cancel();
        // The price is a setting of the server. A player's game waits for its word.
        if (!player.level().isClientSide()) {
            cost.set(0);
            boolean offered = Obol.isOffered(player, inputSlots.getItem(0), inputSlots.getItem(1));
            resultSlots.setItem(0, offered ? new ItemStack(Obol.ITEM) : ItemStack.EMPTY);
            broadcastChanges();
        }
    }

    // Asked again, as they may have got one from elsewhere meanwhile.
    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void slopVigils$mayTake(
            Player taker, boolean hasStack, CallbackInfoReturnable<Boolean> callback) {
        if (resultSlots.getItem(0).is(Obol.ITEM) && slopVigils$isCoin()) {
            callback.setReturnValue(
                    taker.level().isClientSide()
                            || Obol.isOffered(taker, inputSlots.getItem(0), inputSlots.getItem(1)));
        }
    }

    @Inject(method = "onTake", at = @At("HEAD"), cancellable = true)
    private void slopVigils$pay(Player taker, ItemStack taken, CallbackInfo callback) {
        // What was taken is nothing any more if it went straight into the inventory.
        if (!slopVigils$isCoin()) {
            return;
        }
        callback.cancel();
        for (int slot = 0; slot < 2; slot++) {
            ItemStack left = inputSlots.getItem(slot).copy();
            left.shrink(Obol.price(left));
            inputSlots.setItem(slot, left);
        }
        access.execute((level, pos) -> level.levelEvent(1030, pos, 0));
    }
}
