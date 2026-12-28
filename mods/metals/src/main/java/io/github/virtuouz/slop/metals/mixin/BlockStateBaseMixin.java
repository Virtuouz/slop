package io.github.virtuouz.slop.metals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.metals.impl.Chain;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockStateBaseMixin {
    /** On both sides, so that the player's game shows no cracks either. */
    @ModifyReturnValue(method = "getDestroyProgress", at = @At("RETURN"))
    private float slopMetals$noProgress(
            float progress, Player player, BlockGetter level, BlockPos at) {
        return progress > 0 && Chain.holds(player, (BlockState) (Object) this) ? 0 : progress;
    }
}
