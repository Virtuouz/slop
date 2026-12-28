package io.github.virtuouz.slop.metals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.metals.impl.Chain;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    @ModifyReturnValue(method = "isCorrectToolForDrops", at = @At("RETURN"))
    private boolean slopMetals$askTheChain(boolean usual, BlockState state) {
        return Chain.allows((ItemStack) (Object) this, state, usual);
    }
}
