package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.testbed.Film;
import io.github.virtuouz.slop.testbed.FilmSet;
import io.github.virtuouz.slop.testbed.SetSky;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The sky stays too: see {@link FilmFogMixin}. */
@Mixin(LevelRenderer.class)
abstract class FilmSkyMixin {
    @Inject(method = "doesMobEffectBlockSky", at = @At("HEAD"), cancellable = true)
    private void slop_testbed$seeSky(CallbackInfoReturnable<Boolean> info) {
        if (Film.view() != null) {
            info.setReturnValue(false);
        }
    }

    @Inject(method = "renderSky", at = @At("HEAD"), cancellable = true)
    private void slop_testbed$sky(
            Matrix4f view,
            Matrix4f projection,
            float part,
            Camera camera,
            boolean thick,
            Runnable fog,
            CallbackInfo info) {
        FilmSet set = FilmSet.current();
        if (set != FilmSet.OFF) {
            fog.run();
            SetSky.draw(view, set);
            info.cancel();
        }
    }

    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void slop_testbed$clouds(CallbackInfo info) {
        if (FilmSet.current() != FilmSet.OFF) {
            info.cancel();
        }
    }
}
