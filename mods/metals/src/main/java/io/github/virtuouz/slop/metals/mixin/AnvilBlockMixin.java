package io.github.virtuouz.slop.metals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.metals.impl.anvil.MetalAnvil;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The game takes any anvil that it doesn't know for one that is used up. */
@Mixin(AnvilBlock.class)
abstract class AnvilBlockMixin {
    @ModifyReturnValue(method = "damage", at = @At("RETURN"))
    private static BlockState slop_metals$last(BlockState worn, BlockState before) {
        return before.getBlock() instanceof MetalAnvil ? before : worn;
    }
}
