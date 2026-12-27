package io.github.virtuouz.slop.core.api.placed.mixin;

import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every change of a block in a world, so it has to be quick. */
@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
    @Shadow @Final Level level;

    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void slopCore$record(
            BlockPos pos,
            BlockState state,
            boolean moved,
            CallbackInfoReturnable<BlockState> result) {
        BlockState before = result.getReturnValue();
        if (before == null || level.isClientSide) {
            return;
        }
        if (state.isAir()) {
            PlacedBlocks.set((LevelChunk) (Object) this, pos, false);
        } else if (!before.is(state.getBlock()) && PlacedBlocks.isPlacing()) {
            PlacedBlocks.set((LevelChunk) (Object) this, pos, true);
        }
    }
}
