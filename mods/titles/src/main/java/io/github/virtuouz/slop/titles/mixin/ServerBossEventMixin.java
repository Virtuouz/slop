package io.github.virtuouz.slop.titles.mixin;

import io.github.virtuouz.slop.titles.impl.ServerTitles;
import java.util.Set;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What a mod said about a bar goes out before the bar, so that it never shows in another style. */
@Mixin(ServerBossEvent.class)
public abstract class ServerBossEventMixin {
    @Shadow @Final private Set<ServerPlayer> players;

    @Inject(method = "addPlayer", at = @At("HEAD"))
    private void slop_titles$describe(ServerPlayer player, CallbackInfo ci) {
        if (!players.contains(player)) {
            ServerTitles.joins((ServerBossEvent) (Object) this, player);
        }
    }
}
