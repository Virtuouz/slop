package io.github.virtuouz.slop.weapons.mixin;

import io.github.virtuouz.slop.weapons.impl.WorkbenchMenu;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla throws what lies in an open table on the ground when a player leaves, where it may
 * despawn. This runs on the server thread just before, while the items can still go into the
 * inventory and be saved with it.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "disconnect", at = @At("HEAD"))
    private void slopWeapons$closeWorkbench(CallbackInfo callback) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (player.containerMenu instanceof WorkbenchMenu) {
            player.doCloseContainer();
        }
    }
}
