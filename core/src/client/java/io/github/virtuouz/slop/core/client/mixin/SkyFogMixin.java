package io.github.virtuouz.slop.core.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.core.client.sky.SceneSkies;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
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
    private static void slopCore$mist(
            Camera camera,
            float partial,
            ClientLevel level,
            int distance,
            float darken,
            CallbackInfo info) {
        var frame = SceneSkies.hidden(camera) ? null : SceneSkies.frame();
        if (frame == null) return;
        float share = SceneSkies.fog(frame);
        fogRed = Mth.lerp(share, fogRed, (frame.fog() >> 16 & 255) / 255F);
        fogGreen = Mth.lerp(share, fogGreen, (frame.fog() >> 8 & 255) / 255F);
        fogBlue = Mth.lerp(share, fogBlue, (frame.fog() & 255) / 255F);
        RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0);
    }

    @Inject(method = "setupFog", at = @At("TAIL"))
    private static void slopCore$bank(
            Camera camera,
            FogRenderer.FogMode mode,
            float distance,
            boolean thick,
            float partial,
            CallbackInfo info) {
        if (thick || mode != FogRenderer.FogMode.FOG_TERRAIN || SceneSkies.hidden(camera)) return;
        var frame = SceneSkies.frame();
        if (frame == null) return;
        float share = SceneSkies.fog(frame);
        float start = RenderSystem.getShaderFogStart();
        float end = RenderSystem.getShaderFogEnd();
        RenderSystem.setShaderFogStart(Mth.lerp(share, start, Math.min(start, 26)));
        RenderSystem.setShaderFogEnd(Mth.lerp(share, end, Math.min(end, 92)));
    }
}
