package io.github.virtuouz.slop.downed.client.mixin;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.downed.client.SlopDownedClient;
import io.github.virtuouz.slop.downed.impl.Hands;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @Shadow @Final public ClientPacketListener connection;

    private LocalPlayer slopDowned$self() {
        return (LocalPlayer) (Object) this;
    }

    /** Bleeding isn't a blow each second: no tilt and no red. Real blows come with a message. */
    @Inject(method = "hurtTo", at = @At("HEAD"), cancellable = true)
    private void slopDowned$bleed(float health, CallbackInfo info) {
        if (SlopDownedClient.quiet(slopDowned$self())) {
            slopDowned$self().setHealth(health);
            info.cancel();
        }
    }

    /** As when rowing: the hands sink out of sight, and neither attack nor use anything. */
    @Inject(method = "isHandsBusy", at = @At("HEAD"), cancellable = true)
    private void slopDowned$hands(CallbackInfoReturnable<Boolean> info) {
        LocalPlayer self = slopDowned$self();
        if (Downed.is(self)
                && !Hands.mayUse(self, self.getMainHandItem())
                && !Hands.mayUse(self, self.getOffhandItem())) {
            info.setReturnValue(true);
        }
    }

    @Inject(method = "canStartSprinting", at = @At("HEAD"), cancellable = true)
    private void slopDowned$noSprint(CallbackInfoReturnable<Boolean> info) {
        if (Downed.is(slopDowned$self())) {
            info.setReturnValue(false);
        }
    }

    /** Only asks. The game would take the item out of the hand before the server has its say. */
    @Inject(method = "drop", at = @At("HEAD"), cancellable = true)
    private void slopDowned$drop(boolean all, CallbackInfoReturnable<Boolean> info) {
        if (Downed.is(slopDowned$self())) {
            connection.send(
                    new ServerboundPlayerActionPacket(
                            all ? Action.DROP_ALL_ITEMS : Action.DROP_ITEM,
                            BlockPos.ZERO,
                            Direction.DOWN));
            info.setReturnValue(false);
        }
    }
}
