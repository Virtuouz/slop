package io.github.virtuouz.slop.packs.mixin;

import io.github.virtuouz.slop.packs.impl.WornPacks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The pack on the back drops where and when the inventory does, so graves catch it as well. */
@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(
            method = "dropEquipment",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/player/Inventory;dropAll()V",
                            shift = At.Shift.AFTER))
    private void slopPacks$drop(CallbackInfo info) {
        if ((Object) this instanceof ServerPlayer player) {
            WornPacks.drop(player);
        }
    }
}
