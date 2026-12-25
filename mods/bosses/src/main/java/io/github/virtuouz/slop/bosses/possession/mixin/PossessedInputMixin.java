package io.github.virtuouz.slop.bosses.possession.mixin;

import io.github.virtuouz.slop.bosses.possession.Possessed;
import io.github.virtuouz.slop.bosses.possession.Possessions;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Nothing a held player presses counts, whatever their game sends. Applied before Fabric's own
 * mixins, so that other mods' messages stop here too.
 */
@Mixin(value = ServerGamePacketListenerImpl.class, priority = 900)
abstract class PossessedInputMixin {
    // Past the handover to the server's own thread.
    private static final String ON_THE_SERVER =
            "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread("
                    + "Lnet/minecraft/network/protocol/Packet;"
                    + "Lnet/minecraft/network/PacketListener;"
                    + "Lnet/minecraft/server/level/ServerLevel;)V";

    @Shadow public ServerPlayer player;
    @Shadow private boolean clientIsFloating;
    @Shadow private int aboveGroundTickCount;

    @Shadow
    public abstract void ackBlockChangesUpTo(int sequence);

    @Inject(
            method = {
                "handleMovePlayer",
                "handleMoveVehicle",
                "handlePaddleBoat",
                "handlePlayerInput",
                "handlePlayerCommand",
                "handlePlayerAbilities",
                "handleInteract",
                "handleAnimate",
                "handleContainerButtonClick",
                "handlePlaceRecipe",
                "handleSetCreativeModeSlot",
                "handlePickItem",
                "handleRenameItem",
                "handleSetBeaconPacket",
                "handleSelectTrade",
                "handleEditBook",
                "handleSignUpdate",
                "handleTeleportToEntityPacket",
                "handleSetCommandBlock",
                "handleSetCommandMinecart",
                "handleSetStructureBlock",
                "handleSetJigsawBlock",
                "handleJigsawGenerate"
            },
            at = @At(value = "INVOKE", target = ON_THE_SERVER, shift = At.Shift.AFTER),
            cancellable = true)
    private void slop_bosses$held(CallbackInfo info) {
        if (Possessed.is(player)) {
            info.cancel();
        }
    }

    // What their game has already shown of these is taken back.

    @Inject(
            method = "handlePlayerAction",
            at = @At(value = "INVOKE", target = ON_THE_SERVER, shift = At.Shift.AFTER),
            cancellable = true)
    private void slop_bosses$action(ServerboundPlayerActionPacket packet, CallbackInfo info) {
        if (Possessed.is(player)) {
            ackBlockChangesUpTo(packet.getSequence());
            player.containerMenu.sendAllDataToRemote();
            info.cancel();
        }
    }

    @Inject(
            method = "handleUseItemOn",
            at = @At(value = "INVOKE", target = ON_THE_SERVER, shift = At.Shift.AFTER),
            cancellable = true)
    private void slop_bosses$useOn(ServerboundUseItemOnPacket packet, CallbackInfo info) {
        if (Possessed.is(player)) {
            ackBlockChangesUpTo(packet.getSequence());
            player.containerMenu.sendAllDataToRemote();
            info.cancel();
        }
    }

    @Inject(
            method = "handleUseItem",
            at = @At(value = "INVOKE", target = ON_THE_SERVER, shift = At.Shift.AFTER),
            cancellable = true)
    private void slop_bosses$use(ServerboundUseItemPacket packet, CallbackInfo info) {
        if (Possessed.is(player)) {
            ackBlockChangesUpTo(packet.getSequence());
            player.containerMenu.sendAllDataToRemote();
            info.cancel();
        }
    }

    @Inject(
            method = "handleSetCarriedItem",
            at = @At(value = "INVOKE", target = ON_THE_SERVER, shift = At.Shift.AFTER),
            cancellable = true)
    private void slop_bosses$slot(ServerboundSetCarriedItemPacket packet, CallbackInfo info) {
        if (Possessed.is(player)) {
            player.connection.send(
                    new ClientboundSetCarriedItemPacket(player.getInventory().selected));
            info.cancel();
        }
    }

    @Inject(
            method = "handleContainerClick",
            at = @At(value = "INVOKE", target = ON_THE_SERVER, shift = At.Shift.AFTER),
            cancellable = true)
    private void slop_bosses$click(ServerboundContainerClickPacket packet, CallbackInfo info) {
        if (Possessed.is(player)) {
            player.containerMenu.sendAllDataToRemote();
            info.cancel();
        }
    }

    // Commands can move and give; operators keep theirs. Talking is left alone.

    @Inject(method = "performUnsignedChatCommand", at = @At("HEAD"), cancellable = true)
    private void slop_bosses$command(String command, CallbackInfo info) {
        if (Possessed.is(player) && !player.hasPermissions(2)) {
            info.cancel();
        }
    }

    @Inject(method = "performSignedChatCommand", at = @At("HEAD"), cancellable = true)
    private void slop_bosses$signed(
            ServerboundChatCommandSignedPacket packet,
            net.minecraft.network.chat.LastSeenMessages lastSeen,
            CallbackInfo info) {
        if (Possessed.is(player) && !player.hasPermissions(2)) {
            info.cancel();
        }
    }

    /** Messages of mods, such as a fighting mod's roll. The game's own channels stay. */
    @Inject(method = "handleCustomPayload", at = @At("HEAD"), cancellable = true)
    private void slop_bosses$mods(ServerboundCustomPayloadPacket packet, CallbackInfo info) {
        if (Possessed.is(player)
                && !packet.payload().type().id().getNamespace().equals("minecraft")) {
            info.cancel();
        }
    }

    /** Someone who was in the air when it began is not kicked for flying. */
    @Inject(method = "tick", at = @At("HEAD"))
    private void slop_bosses$floating(CallbackInfo info) {
        if (Possessed.is(player)) {
            clientIsFloating = false;
            aboveGroundTickCount = 0;
        }
    }

    @Inject(method = "teleport(DDDFFLjava/util/Set;)V", at = @At("HEAD"))
    private void slop_bosses$teleported(
            double x,
            double y,
            double z,
            float yRot,
            float xRot,
            java.util.Set<net.minecraft.world.entity.RelativeMovement> relative,
            CallbackInfo info) {
        Possessions.teleported(player, x, y, z);
    }
}
