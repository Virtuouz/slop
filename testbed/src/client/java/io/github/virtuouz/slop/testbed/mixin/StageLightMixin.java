package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.testbed.Stage;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightTexture.class)
abstract class StageLightMixin {
    @Shadow private float blockLightRedFlicker;

    @Inject(method = "tick", at = @At("TAIL"))
    private void steadyLight(CallbackInfo info) {
        if (Stage.busy()) blockLightRedFlicker = 0;
    }
}
