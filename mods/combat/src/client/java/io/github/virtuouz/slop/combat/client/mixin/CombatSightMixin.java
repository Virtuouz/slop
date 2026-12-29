package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.camera.Sight;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class CombatSightMixin {
    /** Hide both sights when another mod cancels the crosshair, as while tracing a spell. */
    @Inject(
            method = "renderCrosshair",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z"))
    private void slop_combat$sight(GuiGraphics graphics, DeltaTracker delta, CallbackInfo info) {
        Sight.render(graphics, delta);
    }
}
