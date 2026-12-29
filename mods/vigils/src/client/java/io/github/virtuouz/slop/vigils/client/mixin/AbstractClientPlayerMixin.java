package io.github.virtuouz.slop.vigils.client.mixin;

import io.github.virtuouz.slop.vigils.client.journey.ClientJourneys;
import io.github.virtuouz.slop.vigils.client.journey.Showing;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Standing rooted would narrow the view as if slowed; the picture of the journey decides. */
@Mixin(AbstractClientPlayer.class)
abstract class AbstractClientPlayerMixin {
    @Inject(method = "getFieldOfViewModifier", at = @At("HEAD"), cancellable = true)
    private void slop_vigils$view(CallbackInfoReturnable<Float> info) {
        Showing now = ClientJourneys.of((AbstractClientPlayer) (Object) this);
        if (now != null) {
            info.setReturnValue(now.view());
        }
    }
}
