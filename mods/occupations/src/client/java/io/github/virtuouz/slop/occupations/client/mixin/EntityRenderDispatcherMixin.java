package io.github.virtuouz.slop.occupations.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.occupations.client.body.Workers;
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
    private void slop_occupations$makeRenderer(
            CallbackInfo info, @Local EntityRendererProvider.Context context) {
        Workers.reload(context);
    }

    /** Fabric picks renderers by kind of mob, but only those with an occupation get another. */
    @ModifyReturnValue(method = "getRenderer", at = @At("RETURN"))
    private EntityRenderer<?> slop_occupations$drawWorkers(
            EntityRenderer<?> renderer, @Local(argsOnly = true) Entity entity) {
        EntityRenderer<?> own = Workers.renderer(entity);
        return own == null ? renderer : own;
    }
}
