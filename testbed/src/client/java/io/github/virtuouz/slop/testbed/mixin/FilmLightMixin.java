package io.github.virtuouz.slop.testbed.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.virtuouz.slop.testbed.FilmSet;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightTexture.class)
abstract class FilmLightMixin {
    @Shadow @Final private NativeImage lightPixels;

    @Inject(
            method = "updateLightTexture",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/texture/DynamicTexture;upload()V"))
    private void slop_testbed$light(CallbackInfo info) {
        FilmSet set = FilmSet.current();
        if (set != FilmSet.OFF) {
            for (int sky = 0; sky < 16; sky++) {
                for (int torch = 0; torch < 16; torch++) {
                    lightPixels.setPixelRGBA(torch, sky, set.color(torch, sky));
                }
            }
        }
    }
}
