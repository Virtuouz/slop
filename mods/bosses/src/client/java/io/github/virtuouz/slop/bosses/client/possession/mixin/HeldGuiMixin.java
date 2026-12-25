package io.github.virtuouz.slop.bosses.client.possession.mixin;

import io.github.virtuouz.slop.bosses.client.possession.ClientPossession;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Health, hunger and the hotbar stay the player's own; there is nothing to aim. */
@Mixin(Gui.class)
abstract class HeldGuiMixin {
    @Inject(method = "getCameraPlayer", at = @At("HEAD"), cancellable = true)
    private void slop_bosses$own(CallbackInfoReturnable<Player> info) {
        if (ClientPossession.body() != null) {
            info.setReturnValue(Minecraft.getInstance().player);
        }
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void slop_bosses$noAim(GuiGraphics graphics, DeltaTracker timer, CallbackInfo info) {
        if (ClientPossession.body() != null) {
            info.cancel();
        }
    }
}
