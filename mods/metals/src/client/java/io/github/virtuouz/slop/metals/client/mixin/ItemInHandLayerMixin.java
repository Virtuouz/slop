package io.github.virtuouz.slop.metals.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.metals.client.HammerInHand;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemInHandLayer.class)
abstract class ItemInHandLayerMixin {
    @WrapMethod(
            method =
                    "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V")
    private void slop_metals$hammer(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            LivingEntity holder,
            float limbs,
            float limbAmount,
            float partial,
            float age,
            float yaw,
            float pitch,
            Operation<Void> usual) {
        HammerInHand.draw(() ->
                usual.call(
                        poseStack,
                        buffers,
                        light,
                        holder,
                        limbs,
                        limbAmount,
                        partial,
                        age,
                        yaw,
                        pitch));
    }
}
