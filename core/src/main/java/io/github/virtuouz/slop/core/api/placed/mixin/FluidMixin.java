package io.github.virtuouz.slop.core.api.placed.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.LavaFluid;
import org.spongepowered.asm.mixin.Mixin;

/** What flows out of a placed fluid, or what it turns other fluids into, is a player's too. */
@Mixin({FlowingFluid.class, LavaFluid.class})
abstract class FluidMixin {
    @WrapMethod(method = "spreadTo")
    private void slopCore$record(
            LevelAccessor level,
            BlockPos pos,
            BlockState state,
            Direction direction,
            FluidState fluid,
            Operation<Void> original) {
        if (level instanceof ServerLevel server
                && PlacedBlocks.isPlaced(server, pos.relative(direction.getOpposite()))) {
            PlacedBlocks.placing(() -> original.call(level, pos, state, direction, fluid));
        } else {
            original.call(level, pos, state, direction, fluid);
        }
    }
}
