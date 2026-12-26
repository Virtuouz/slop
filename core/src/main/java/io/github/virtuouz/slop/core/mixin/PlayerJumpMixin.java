package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.impl.combat.JumpUses;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hears of a player's jump, while they are still where they jumped off. */
@Mixin(Player.class)
public abstract class PlayerJumpMixin {
    @Inject(method = "jumpFromGround", at = @At("HEAD"))
    private void slopCore$jumped(CallbackInfo callback) {
        if ((Object) this instanceof ServerPlayer player) {
            JumpUses.jumped(player);
        }
    }
}
