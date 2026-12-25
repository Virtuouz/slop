package io.github.virtuouz.slop.bosses.placed.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.bosses.placed.PlacedBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FallingBlockEntity.class)
abstract class FallingBlockEntityMixin {
    @WrapMethod(method = "fall")
    private static FallingBlockEntity slopBosses$takeOff(
            Level level, BlockPos pos, BlockState state, Operation<FallingBlockEntity> original) {
        boolean placed = level instanceof ServerLevel server && PlacedBlocks.isPlaced(server, pos);
        FallingBlockEntity entity = original.call(level, pos, state);
        if (placed) {
            entity.setAttached(PlacedBlocks.fallingMark(), true);
        }
        return entity;
    }

    @WrapOperation(
            method = "tick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean slopBosses$land(
            Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        if (((FallingBlockEntity) (Object) this).hasAttached(PlacedBlocks.fallingMark())) {
            return PlacedBlocks.placing(() -> original.call(level, pos, state, flags));
        }
        return original.call(level, pos, state, flags);
    }
}
