package io.github.virtuouz.slop.combat.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.combat.client.camera.CombatCamera;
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
    @ModifyExpressionValue(
            method = "renderCrosshair",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z"))
    private boolean slop_combat$own(boolean own) {
        return own && !CombatCamera.move().detached();
    }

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
