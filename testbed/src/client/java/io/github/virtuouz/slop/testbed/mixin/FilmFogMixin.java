package io.github.virtuouz.slop.testbed.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.testbed.Film;
import io.github.virtuouz.slop.testbed.FilmSet;
import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A blinded player sees nothing far away, but a film from outside still shows who blinds them. */
@Mixin(FogRenderer.class)
abstract class FilmFogMixin {
    @Inject(method = "getPriorityFogFunction", at = @At("HEAD"), cancellable = true)
    private static void slop_testbed$seeBlinded(CallbackInfoReturnable<Object> info) {
        if (Film.view() != null) {
            info.setReturnValue(null);
        }
    }

    @Inject(method = "setupFog", at = @At("TAIL"))
    private static void slop_testbed$haze(CallbackInfo info) {
        FilmSet set = FilmSet.current();
        if (set != FilmSet.OFF) {
            RenderSystem.setShaderFogStart(set == FilmSet.PLAIN ? -7 : 2);
            RenderSystem.setShaderFogEnd(set.distance);
        }
    }

    @Inject(method = "levelFogColor", at = @At("TAIL"))
    private static void slop_testbed$tint(CallbackInfo info) {
        FilmSet set = FilmSet.current();
        if (set != FilmSet.OFF) {
            RenderSystem.setShaderFogColor(
                    (set.fog >> 16) / 255F, (set.fog >> 8 & 255) / 255F, (set.fog & 255) / 255F);
        }
    }
}
