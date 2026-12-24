package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.combat.impl.dual.HandSwap;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;

/** No screen is told that items moved, so no packet and no advancement comes of it. */
@Mixin(AbstractContainerMenu.class)
abstract class HandSwapMenuMixin {
    @WrapMethod(method = "broadcastChanges")
    private void slop_combat$trueSlots(Operation<Void> original) {
        Player was = HandSwap.pause();
        try {
            original.call();
        } finally {
            HandSwap.resume(was);
        }
    }

    @WrapMethod(method = "broadcastFullState")
    private void slop_combat$trueState(Operation<Void> original) {
        Player was = HandSwap.pause();
        try {
            original.call();
        } finally {
            HandSwap.resume(was);
        }
    }

    // Sent on a change of dimension, for one.
    @WrapMethod(method = "sendAllDataToRemote")
    private void slop_combat$trueData(Operation<Void> original) {
        Player was = HandSwap.pause();
        try {
            original.call();
        } finally {
            HandSwap.resume(was);
        }
    }
}
