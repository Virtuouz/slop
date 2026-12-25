package io.github.virtuouz.slop.bosses.possession.mixin;

import io.github.virtuouz.slop.bosses.possession.Possessions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whoever leaves has their body back before they are saved. */
@Mixin(PlayerList.class)
abstract class PossessedLeaveMixin {
    @Inject(method = "remove", at = @At("HEAD"))
    private void slop_bosses$leaving(ServerPlayer player, CallbackInfo info) {
        Possessions.release(player);
    }
}
