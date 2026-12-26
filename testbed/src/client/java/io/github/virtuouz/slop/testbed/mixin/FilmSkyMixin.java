package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.testbed.Film;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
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
}
