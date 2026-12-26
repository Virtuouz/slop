package io.github.virtuouz.slop.downed.mixin;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.downed.impl.Hands;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What a player can do with items for which there is no event. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerMixin {
    @Shadow public ServerPlayer player;

    // After the move to the server's thread, here and below.
    @Inject(
            method = "handlePlayerAction",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V",
                            shift = At.Shift.AFTER),
            cancellable = true)
    private void slopDowned$dropAndSwap(ServerboundPlayerActionPacket packet, CallbackInfo info) {
        if (!Downed.is(player)) {
            return;
        }
        switch (packet.getAction()) {
            case DROP_ITEM, DROP_ALL_ITEMS -> {
                Hands.drops(player);
                info.cancel();
            }
            case SWAP_ITEM_WITH_OFFHAND -> {
                Hands.restore(player);
                info.cancel();
            }
            default -> {}
        }
    }

    @Inject(
            method = {"handleContainerClick", "handlePlaceRecipe", "handleContainerButtonClick"},
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V",
                            shift = At.Shift.AFTER),
            cancellable = true)
    private void slopDowned$noInventory(CallbackInfo info) {
        if (Downed.is(player)) {
            Hands.restore(player);
            info.cancel();
        }
    }
}
