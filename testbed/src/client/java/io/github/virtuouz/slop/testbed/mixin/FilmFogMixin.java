package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.testbed.Film;
import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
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
}
