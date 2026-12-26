package io.github.virtuouz.slop.downed.client.mixin;

import io.github.virtuouz.slop.core.api.combat.Downed;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
abstract class AbstractClientPlayerMixin {
    /** Crawling is so slow that the game would zoom in on it. */
    @Inject(method = "getFieldOfViewModifier", at = @At("HEAD"), cancellable = true)
    private void slopDowned$noZoom(CallbackInfoReturnable<Float> info) {
        if (Downed.is((AbstractClientPlayer) (Object) this)) {
            info.setReturnValue(1F);
        }
    }
}
