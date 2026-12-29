package io.github.virtuouz.slop.vigils.client.mixin;

import io.github.virtuouz.slop.vigils.client.journey.ClientJourneys;
import io.github.virtuouz.slop.vigils.client.journey.Showing;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Moves the body with all it wears. The ground hides what is below it. */
@Mixin(PlayerRenderer.class)
abstract class PlayerRendererMixin {
    @Inject(
            method =
                    "getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;",
            at = @At("RETURN"),
            cancellable = true)
    private void slop_vigils$sink(
            AbstractClientPlayer player, float partialTick, CallbackInfoReturnable<Vec3> info) {
        Showing now = ClientJourneys.of(player);
        float down = now == null ? 0 : now.sinks(player.position());
        if (down > 0) {
            info.setReturnValue(info.getReturnValue().add(0, -down, 0));
        }
    }
}
