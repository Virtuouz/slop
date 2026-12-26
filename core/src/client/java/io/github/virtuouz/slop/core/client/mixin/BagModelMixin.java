package io.github.virtuouz.slop.core.client.mixin;

import io.github.virtuouz.slop.core.client.BagLooks;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The vanilla item that is a loot bag gets the bag's model. */
@Mixin(ItemRenderer.class)
abstract class BagModelMixin {
    @Inject(method = "getModel", at = @At("HEAD"), cancellable = true)
    private void slopCore$bag(
            ItemStack stack,
            @Nullable Level level,
            @Nullable LivingEntity holder,
            int seed,
            CallbackInfoReturnable<BakedModel> result) {
        BagLooks.model(stack).ifPresent(result::setReturnValue);
    }
}
