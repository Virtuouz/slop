package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.testbed.Film;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class FilmDrawnMixin {
    @Inject(
            method = "render",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lcom/mojang/blaze3d/systems/RenderSystem;clear(IZ)V",
                            ordinal = 0))
    private void slop_testbed$beforeOverlays(CallbackInfo info) {
        Film.beforeOverlays();
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void slop_testbed$drawn(CallbackInfo info) {
        Film.drawn();
        io.github.virtuouz.slop.testbed.DuelClient.drawn();
    }
}
