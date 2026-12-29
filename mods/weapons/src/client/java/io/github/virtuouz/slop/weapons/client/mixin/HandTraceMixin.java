package io.github.virtuouz.slop.weapons.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.weapons.client.FeederCord;
import io.github.virtuouz.slop.weapons.client.HandTrace;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class HandTraceMixin {
    @Inject(method = "renderItem", at = @At("HEAD"))
    private void slop_weapons$trace(
            LivingEntity holder,
            ItemStack stack,
            ItemDisplayContext context,
            boolean left,
            PoseStack poses,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        FeederCord.hand(holder, stack, context, left, poses, buffers);
        HandTrace.sample(holder, stack, context, left, poses);
    }
}
