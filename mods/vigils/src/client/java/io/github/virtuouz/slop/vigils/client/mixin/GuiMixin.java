package io.github.virtuouz.slop.vigils.client.mixin;

import io.github.virtuouz.slop.vigils.client.journey.ClientJourneys;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Below the hearts and the hotbar, so that a traveler always sees how they are. */
@Mixin(Gui.class)
abstract class GuiMixin {
    @Inject(method = "renderCameraOverlays", at = @At("TAIL"))
    private void slop_vigils$veil(GuiGraphics graphics, DeltaTracker time, CallbackInfo info) {
        ClientJourneys.veil(graphics);
    }
}
