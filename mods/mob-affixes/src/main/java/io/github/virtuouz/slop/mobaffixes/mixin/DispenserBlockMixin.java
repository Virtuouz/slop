package io.github.virtuouz.slop.mobaffixes.mixin;

import io.github.virtuouz.slop.mobaffixes.mob.SpawnEggs;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla uses up an egg even if nothing came out of it, so ours are dispensed their own way. */
@Mixin(DispenserBlock.class)
abstract class DispenserBlockMixin {
    @Inject(method = "getDispenseMethod", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$spawnEgg(
            Level level, ItemStack stack, CallbackInfoReturnable<DispenseItemBehavior> result) {
        if (SpawnEggs.tier(stack).isPresent()) {
            result.setReturnValue(SpawnEggs.DISPENSE);
        }
    }
}
