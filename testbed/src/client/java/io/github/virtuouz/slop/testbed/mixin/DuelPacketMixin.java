package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.testbed.Duel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class DuelPacketMixin {
    @Unique private Vec3 beforePosition;

    @Inject(method = "handleMovePlayer", at = @At("HEAD"))
    private void before(CallbackInfo info) {
        var game = Minecraft.getInstance();
        if (game.isSameThread() && game.player != null) beforePosition = game.player.position();
    }

    @Inject(method = "handleMovePlayer", at = @At("RETURN"))
    private void after(CallbackInfo info) {
        if (beforePosition != null)
            Duel.event(
                    "snap", beforePosition.distanceTo(Minecraft.getInstance().player.position()));
        beforePosition = null;
    }

    @Inject(method = "handleDamageEvent", at = @At("RETURN"))
    private void hurt(ClientboundDamageEventPacket packet, CallbackInfo info) {
        Duel.event("damage", packet.entityId());
    }
}
