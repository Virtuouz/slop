package io.github.virtuouz.slop.bosses.shatter.mixin;

import io.github.virtuouz.slop.bosses.shatter.IslandBreaks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What somebody rides alone is saved with them, and not with its chunk. */
@Mixin(PlayerList.class)
abstract class PlayerListMixin {
    @Inject(method = "save", at = @At("HEAD"))
    private void slopBosses$beforeSave(ServerPlayer player, CallbackInfo info) {
        IslandBreaks.beforeSave(player);
    }
}
