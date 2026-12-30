package io.github.virtuouz.slop.combat.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.combat.client.ClientBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void slop_combat$guard(CallbackInfo info) {
        ClientBlocks.beforeUse((Minecraft) (Object) this);
    }

    @WrapOperation(
            method = "handleKeybinds",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;releaseUsingItem(Lnet/minecraft/world/entity/player/Player;)V"))
    private void slop_combat$keepShield(
            MultiPlayerGameMode mode, Player player, Operation<Void> original) {
        if (!(player instanceof LocalPlayer local && ClientBlocks.holdingShield(local)))
            original.call(mode, player);
    }

    /** While a weapon blocks, the held use key does nothing else, as with a raised shield. */
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void slop_combat$blocking(CallbackInfo info) {
        if (ClientBlocks.isUp()) {
            info.cancel();
        }
    }

    // Only reached when nothing took the click: the doors, trades and items all return early.
    @Inject(method = "startUseItem", at = @At("TAIL"))
    private void slop_combat$block(CallbackInfo info) {
        ClientBlocks.raise((Minecraft) (Object) this);
    }
}
