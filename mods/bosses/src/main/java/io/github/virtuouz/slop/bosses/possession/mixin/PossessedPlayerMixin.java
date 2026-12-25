package io.github.virtuouz.slop.bosses.possession.mixin;

import io.github.virtuouz.slop.bosses.possession.Possessed;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A held player picks nothing up and hits nothing. */
@Mixin(Player.class)
abstract class PossessedPlayerMixin implements Possessed {
    // Read by the network thread too.
    @Unique private volatile boolean slop_bosses$possessed;

    @Override
    public void slop_bosses$setPossessed(boolean possessed) {
        slop_bosses$possessed = possessed;
    }

    @Override
    public boolean slop_bosses$possessed() {
        return slop_bosses$possessed;
    }

    @Inject(method = "touch", at = @At("HEAD"), cancellable = true)
    private void slop_bosses$touch(Entity entity, CallbackInfo info) {
        if (slop_bosses$possessed) {
            info.cancel();
        }
    }

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void slop_bosses$attack(Entity target, CallbackInfo info) {
        if (slop_bosses$possessed) {
            info.cancel();
        }
    }
}
