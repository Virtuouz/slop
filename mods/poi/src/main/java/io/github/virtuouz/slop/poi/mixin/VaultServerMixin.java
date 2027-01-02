package io.github.virtuouz.slop.poi.mixin;

import io.github.virtuouz.slop.poi.world.Neighbors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.block.entity.vault.VaultConfig;
import net.minecraft.world.level.block.entity.vault.VaultServerData;
import net.minecraft.world.level.block.entity.vault.VaultSharedData;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A vault at the edge of a chunk waits for the next chunk instead of making the server wait. */
@Mixin(VaultBlockEntity.Server.class)
abstract class VaultServerMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private static void slopPoi$waitForNeighbors(
            ServerLevel level,
            BlockPos pos,
            BlockState state,
            VaultConfig config,
            VaultServerData server,
            VaultSharedData shared,
            CallbackInfo info) {
        if (!Neighbors.there(level, pos)) {
            info.cancel();
        }
    }
}
