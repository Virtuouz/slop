package io.github.virtuouz.slop.combat.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.camera.CombatCamera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class CombatViewMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void slop_combat$follow(DeltaTracker delta, CallbackInfo info) {
        CombatCamera.frame(Minecraft.getInstance(), delta.getGameTimeDeltaPartialTick(true));
    }

    @ModifyExpressionValue(
            method = {"renderLevel", "renderItemInHand"},
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z"))
    private boolean slop_combat$own(boolean own) {
        return own && !CombatCamera.move().detached();
    }

    // Both projections matter. The hand has its own field of view.
    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private double slop_combat$wide(double original) {
        return CombatCamera.move().fov(original);
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void slop_combat$steady(PoseStack pose, float partial, CallbackInfo info) {
        if (CombatCamera.shoulder(Minecraft.getInstance())) {
            info.cancel();
        }
    }
}
