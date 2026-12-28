package io.github.virtuouz.slop.metals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.metals.impl.Chain;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayerGameMode.class)
abstract class ServerPlayerGameModeMixin {
    @Shadow @Final protected ServerPlayer player;

    /** Other players would see the first crack even where there is no progress. */
    @WrapOperation(
            method = {"handleBlockBreakAction", "incrementDestroyProgress"},
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerLevel;destroyBlockProgress(ILnet/minecraft/core/BlockPos;I)V"))
    private void slopMetals$noFirstCrack(
            ServerLevel level, int breaker, BlockPos at, int stage, Operation<Void> show) {
        boolean none = stage == 0 && Chain.holds(player, level.getBlockState(at));
        show.call(level, breaker, at, none ? -1 : stage);
    }
}
