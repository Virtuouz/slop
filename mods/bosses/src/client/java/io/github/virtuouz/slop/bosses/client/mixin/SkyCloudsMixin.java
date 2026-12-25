package io.github.virtuouz.slop.bosses.client.mixin;

import io.github.virtuouz.slop.bosses.client.sky.SkyClouds;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Around the drawing of the clouds, whoever does it: Sodium draws them from inside the call. A mod
 * that takes the call away keeps its clouds: that is no reason to stop the game.
 */
@Mixin(LevelRenderer.class)
abstract class SkyCloudsMixin {
    private static final String CLOUDS =
            "Lnet/minecraft/client/renderer/LevelRenderer;renderClouds(Lcom/mojang/blaze3d/vertex/"
                    + "PoseStack;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FDDD)V";

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = CLOUDS), require = 0)
    private void slop_bosses$fadeClouds(CallbackInfo info) {
        SkyClouds.start();
    }

    @Inject(
            method = "renderLevel",
            at = @At(value = "INVOKE", target = CLOUDS, shift = At.Shift.AFTER),
            require = 0)
    private void slop_bosses$cloudsDrawn(CallbackInfo info) {
        SkyClouds.end();
    }
}
