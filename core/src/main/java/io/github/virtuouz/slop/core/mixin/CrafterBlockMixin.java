package io.github.virtuouz.slop.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.core.impl.gear.GearDraws;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CrafterBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The draw of what a crafter makes, as it ejects it. */
@Mixin(CrafterBlock.class)
public abstract class CrafterBlockMixin {
    @WrapOperation(
            method = "dispenseFrom",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/ItemStack;onCraftedBySystem(Lnet/minecraft/world/level/Level;)V"))
    private void slopCore$draw(
            ItemStack stack, Level level, Operation<Void> original, @Local CraftingInput input) {
        original.call(stack, level);
        GearDraws.crafted(stack, input.items(), level.registryAccess(), level.getRandom());
    }
}
