package io.github.virtuouz.slop.bosses.mixin;

import io.github.virtuouz.slop.bosses.field.ForceFields;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Who a force field keeps in the air isn't flying, and isn't kicked for it. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ForceFieldFlightMixin {
    @Shadow public ServerPlayer player;
    @Shadow private boolean clientIsFloating;

    @Inject(method = "tick", at = @At("HEAD"))
    private void slop_bosses$afloat(CallbackInfo info) {
        if (ForceFields.keepsAfloat(player)) {
            clientIsFloating = false;
        }
    }
}
