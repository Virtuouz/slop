package io.github.virtuouz.slop.core.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.core.client.sky.SceneSkies;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
abstract class SkyFogMixin {
    @Shadow private static float fogRed;
    @Shadow private static float fogGreen;
    @Shadow private static float fogBlue;

    @Inject(method = "setupColor", at = @At("TAIL"))
    private static void slopCore$mist(CallbackInfo info) {
        var frame = SceneSkies.frame();
        if (frame == null) return;
        fogRed = Mth.lerp(frame.opacity(), fogRed, (frame.fog() >> 16 & 255) / 255F);
        fogGreen = Mth.lerp(frame.opacity(), fogGreen, (frame.fog() >> 8 & 255) / 255F);
        fogBlue = Mth.lerp(frame.opacity(), fogBlue, (frame.fog() & 255) / 255F);
        RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0);
    }
}
