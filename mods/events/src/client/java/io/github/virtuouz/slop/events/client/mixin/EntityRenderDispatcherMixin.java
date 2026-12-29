package io.github.virtuouz.slop.events.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.events.client.Figures;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
    @Inject(method = "onResourceManagerReload", at = @At("TAIL"))
    private void slop_events$makeFigureRenderer(
            CallbackInfo info, @Local EntityRendererProvider.Context context) {
        Figures.reload(context);
    }

    /** A figure has the type of a husk, so only what the server said about it tells them apart. */
    @ModifyReturnValue(method = "getRenderer", at = @At("RETURN"))
    private EntityRenderer<?> slop_events$drawFigures(
            EntityRenderer<?> renderer, @Local(argsOnly = true) Entity entity) {
        EntityRenderer<?> own = Figures.renderer(entity);
        return own == null ? renderer : own;
    }
}
