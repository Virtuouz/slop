package io.github.virtuouz.slop.core.client.mixin;

import io.github.virtuouz.slop.core.client.BossFlash;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(OverlayTexture.class)
abstract class OverlayTextureMixin {
    @ModifyArg(
            method = "<init>",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lcom/mojang/blaze3d/platform/NativeImage;setPixelRGBA(III)V",
                            ordinal = 0),
            index = 2)
    private int slop_core$bossFlash(int x, int y, int color) {
        return BossFlash.pixel(x, y, color);
    }
}
