package io.github.virtuouz.slop.core.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.core.client.trait.TraitLooks;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Held items in both views, one's own and others'. */
@Mixin(ItemInHandRenderer.class)
abstract class HeldTraitMixin {
    @Inject(method = "renderItem", at = @At("TAIL"))
    private void slopCore$trait(
            LivingEntity holder,
            ItemStack stack,
            ItemDisplayContext context,
            boolean left,
            PoseStack poses,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        TraitLooks.draw(holder, stack, context, left, poses, buffers);
    }
}
