package io.github.virtuouz.slop.combat.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.combat.impl.dual.HandSwap;
import java.util.function.Consumer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

/** Someone who comes to see the attacker within the hit, as after a teleport, sees true hands. */
@Mixin(ServerEntity.class)
abstract class HandSwapServerEntityMixin {
    @WrapMethod(method = "sendPairingData")
    private void slop_combat$trueHands(
            ServerPlayer viewer,
            Consumer<Packet<ClientGamePacketListener>> packets,
            Operation<Void> original) {
        Player was = HandSwap.pause();
        try {
            original.call(viewer, packets);
        } finally {
            HandSwap.resume(was);
        }
    }
}
