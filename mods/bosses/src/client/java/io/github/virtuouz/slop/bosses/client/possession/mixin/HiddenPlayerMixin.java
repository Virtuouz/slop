package io.github.virtuouz.slop.bosses.client.possession.mixin;

import io.github.virtuouz.slop.bosses.possession.Possessed;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A held player isn't drawn: the body that stands there is the puppet. */
@Mixin(EntityRenderDispatcher.class)
abstract class HiddenPlayerMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void slop_bosses$hide(
            E entity,
            Frustum frustum,
            double x,
            double y,
            double z,
            CallbackInfoReturnable<Boolean> info) {
        if (Possessed.is(entity)) {
            info.setReturnValue(false);
        }
    }
}
