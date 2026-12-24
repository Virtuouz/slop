package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.ClientRolls;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A knockback or a teleport from the server ends the roll's own movement, so that it counts. */
@Mixin(ClientPacketListener.class)
abstract class RollInterruptMixin {
    @Inject(method = "handleSetEntityMotion", at = @At("TAIL"))
    private void slop_combat$knockedBack(
            ClientboundSetEntityMotionPacket packet, CallbackInfo info) {
        var player = Minecraft.getInstance().player;
        if (player != null && packet.getId() == player.getId()) {
            ClientRolls.interrupt();
        }
    }

    @Inject(method = "handleExplosion", at = @At("TAIL"))
    private void slop_combat$blownAway(ClientboundExplodePacket packet, CallbackInfo info) {
        if (packet.getKnockbackX() != 0
                || packet.getKnockbackY() != 0
                || packet.getKnockbackZ() != 0) {
            ClientRolls.interrupt();
        }
    }

    @Inject(method = "handleMovePlayer", at = @At("TAIL"))
    private void slop_combat$teleported(ClientboundPlayerPositionPacket packet, CallbackInfo info) {
        ClientRolls.interrupt();
    }
}
