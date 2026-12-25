package io.github.virtuouz.slop.bosses.mixin;

import io.github.virtuouz.slop.bosses.field.ForceFields;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Before someone who leaves is saved, so that what a force field gives them goes with them. */
@Mixin(PlayerList.class)
abstract class ForceFieldLeaveMixin {
    @Inject(method = "remove", at = @At("HEAD"))
    private void slop_bosses$leaving(ServerPlayer player, CallbackInfo info) {
        ForceFields.left(player);
    }
}
