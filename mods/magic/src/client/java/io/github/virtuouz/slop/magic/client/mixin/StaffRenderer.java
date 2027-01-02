package io.github.virtuouz.slop.magic.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class StaffRenderer {

    @Inject(
            method =
                    "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"),
            cancellable = true)
    private void slop_magic$staff(
            LivingEntity entity,
            float yaw,
            float partial,
            PoseStack stack,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        if (io.github.virtuouz.slop.magic.client.StaffBody.render(
                entity, partial, stack, buffers, light)) info.cancel();
    }
}
