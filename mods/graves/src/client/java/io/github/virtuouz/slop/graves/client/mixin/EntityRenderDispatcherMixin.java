package io.github.virtuouz.slop.graves.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.graves.client.SeenSorrows;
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
    private void slop_graves$makeSorrow(
            CallbackInfo info, @Local EntityRendererProvider.Context context) {
        SeenSorrows.reload(context);
    }

    /** Fabric picks renderers by mob type, but only one horse is Sorrow. */
    @ModifyReturnValue(method = "getRenderer", at = @At("RETURN"))
    private EntityRenderer<?> slop_graves$drawSorrow(
            EntityRenderer<?> renderer, @Local(argsOnly = true) Entity entity) {
        EntityRenderer<?> sorrow = SeenSorrows.renderer(entity);
        return sorrow == null ? renderer : sorrow;
    }
}
