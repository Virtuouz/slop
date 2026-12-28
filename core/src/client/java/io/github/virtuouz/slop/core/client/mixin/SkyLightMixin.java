package io.github.virtuouz.slop.core.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.virtuouz.slop.core.client.sky.SceneSkies;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LightTexture.class)
abstract class SkyLightMixin {
    @Unique private SceneSkies.Frame slopCore$sky;

    @WrapOperation(
            method = "updateLightTexture",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lcom/mojang/blaze3d/platform/NativeImage;setPixelRGBA(III)V"))
    private void slopCore$light(
            NativeImage pixels, int block, int sky, int color, Operation<Void> original) {
        if (block == 0 && sky == 0) slopCore$sky = SceneSkies.frame();
        if (slopCore$sky != null && sky > block) {
            float amount = slopCore$sky.opacity() * (sky - block) / 15F;
            int rgb = slopCore$sky.light();
            int red = Math.min(255, (color & 255) + (int) ((rgb >> 16 & 255) * amount));
            int green = Math.min(255, (color >> 8 & 255) + (int) ((rgb >> 8 & 255) * amount));
            int blue = Math.min(255, (color >> 16 & 255) + (int) ((rgb & 255) * amount));
            color = 0xff000000 | blue << 16 | green << 8 | red;
        }
        original.call(pixels, block, sky, color);
    }
}
