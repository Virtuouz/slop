package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.impl.gear.GearDraws;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Combining two items in the crafting grid makes a new one, which would lose what was rolled. */
@Mixin(RepairItemRecipe.class)
public abstract class RepairItemRecipeMixin {
    @Inject(method = "canCombine", at = @At("HEAD"), cancellable = true)
    private static void slopCore$refuse(
            ItemStack first, ItemStack second, CallbackInfoReturnable<Boolean> callback) {
        if (GearDraws.hasRoll(first) || GearDraws.hasRoll(second)) {
            callback.setReturnValue(false);
        }
    }
}
