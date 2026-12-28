package io.github.virtuouz.slop.graves.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.graves.impl.Compasses;
import io.github.virtuouz.slop.graves.impl.Deaths;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
    @WrapOperation(
            method = "die",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerPlayer;dropAllDeathLoot(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;)V"))
    private void slopGraves$drop(
            ServerPlayer player, ServerLevel level, DamageSource source, Operation<Void> drops) {
        Deaths.drop(player, level, () -> drops.call(player, level, source));
    }

    /** Before a container is shown, old compasses in it go. */
    @Inject(method = "initMenu", at = @At("HEAD"))
    private void slopGraves$compasses(AbstractContainerMenu menu, CallbackInfo info) {
        Compasses.clean((ServerPlayer) (Object) this, menu);
    }
}
