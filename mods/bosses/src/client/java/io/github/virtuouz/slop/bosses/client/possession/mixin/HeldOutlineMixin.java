package io.github.virtuouz.slop.bosses.client.possession.mixin;

import io.github.virtuouz.slop.bosses.client.possession.ClientPossession;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No block is picked out. */
@Mixin(GameRenderer.class)
abstract class HeldOutlineMixin {
    @Inject(method = "shouldRenderBlockOutline", at = @At("HEAD"), cancellable = true)
    private void slop_bosses$none(CallbackInfoReturnable<Boolean> info) {
        if (ClientPossession.body() != null) {
            info.setReturnValue(false);
        }
    }
}
