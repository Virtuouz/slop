package io.github.virtuouz.slop.core.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.core.client.choice.ChoiceControls;
import io.github.virtuouz.slop.core.impl.choice.ChoiceServer;
import net.minecraft.client.MouseHandler;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** After the game's scroll sensitivity and fractional steps, only where the hotbar would move. */
@Mixin(MouseHandler.class)
abstract class ChoiceScrollMixin {
    @WrapOperation(
            method = "onScroll",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/player/Inventory;swapPaint(D)V"))
    private void slopCore$choose(Inventory inventory, double amount, Operation<Void> original) {
        if (!ChoiceServer.enabled() || !ChoiceControls.scroll(amount)) {
            original.call(inventory, amount);
        }
    }
}
