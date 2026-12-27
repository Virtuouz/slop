package io.github.virtuouz.slop.core.api.placed.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(BlockItem.class)
abstract class BlockItemMixin {
    @WrapMethod(method = "place")
    private InteractionResult slopCore$record(
            BlockPlaceContext context, Operation<InteractionResult> original) {
        InteractionResult result = PlacedBlocks.placing(() -> original.call(context));
        // Also what only grew, such as a second slab. Replaced blocks move the position along.
        if (result.consumesAction() && context.getLevel() instanceof ServerLevel level) {
            if (!level.getBlockState(context.getClickedPos()).isAir()) {
                PlacedBlocks.set(level, context.getClickedPos(), true);
            }
        }
        return result;
    }
}
