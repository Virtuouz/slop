package io.github.virtuouz.slop.combat.client.mixin;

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

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void slop_combat$steady(PoseStack pose, float partial, CallbackInfo info) {
        if (CombatCamera.shoulder(Minecraft.getInstance())) {
            info.cancel();
        }
    }
}
