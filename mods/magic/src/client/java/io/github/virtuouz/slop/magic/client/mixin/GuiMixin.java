package io.github.virtuouz.slop.magic.client.mixin;

import io.github.virtuouz.slop.magic.client.Tracer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nobody aims while tracing, and the crosshair would lie right under the sigil. */
@Mixin(Gui.class)
abstract class GuiMixin {
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void slop_magic$noCrosshair(
            GuiGraphics graphics, DeltaTracker delta, CallbackInfo info) {
        if (Tracer.traces()) {
            info.cancel();
        }
    }
}
