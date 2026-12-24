package io.github.virtuouz.slop.bosses.mixin;

import io.github.virtuouz.slop.bosses.field.ForceFields;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ChorusFruitItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tells force fields that a chorus fruit was eaten. */
@Mixin(ChorusFruitItem.class)
abstract class ForceFieldChorusMixin {
    @Inject(method = "finishUsingItem", at = @At("RETURN"))
    private void slop_bosses$chorus(
            ItemStack stack,
            Level level,
            LivingEntity eater,
            CallbackInfoReturnable<ItemStack> result) {
        if (eater instanceof ServerPlayer player) {
            ForceFields.chorus(player);
        }
    }
}
