package io.github.virtuouz.slop.magic.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.magic.client.TrialView;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class TrialCamera {
    @Inject(method = "bobHurt", at = @At("TAIL"))
    private void slop_magic$jolt(PoseStack pose, float partial, CallbackInfo ci) {
        double kick = TrialView.kick();
        if (kick > 0) pose.mulPose(Axis.XP.rotationDegrees((float) (kick * 2.5)));
    }
}
