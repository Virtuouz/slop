package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.combat.impl.dual.HandSwap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

/** Leaving saves the player, and runs other mods' code about them. */
@Mixin(PlayerList.class)
abstract class HandSwapPlayerListMixin {
    @WrapMethod(method = "remove")
    private void slop_combat$leaveWithTrueHands(ServerPlayer player, Operation<Void> original) {
        Player was = HandSwap.pause();
        try {
            original.call(player);
        } finally {
            HandSwap.resume(was);
        }
    }
}
