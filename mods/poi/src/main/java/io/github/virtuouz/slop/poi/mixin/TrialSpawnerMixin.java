package io.github.virtuouz.slop.poi.mixin;

import io.github.virtuouz.slop.poi.world.Neighbors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The same for a trial spawner, see {@link VaultServerMixin}. */
@Mixin(TrialSpawner.class)
abstract class TrialSpawnerMixin {
    @Inject(method = "tickServer", at = @At("HEAD"), cancellable = true)
    private void slopPoi$waitForNeighbors(
            ServerLevel level, BlockPos pos, boolean ominous, CallbackInfo info) {
        if (!Neighbors.there(level, pos)) {
            info.cancel();
        }
    }
}
