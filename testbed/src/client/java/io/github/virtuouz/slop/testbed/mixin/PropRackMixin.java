package io.github.virtuouz.slop.testbed.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.testbed.Props;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
abstract class PropRackMixin {
    @Inject(
            method =
                    "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"))
    private void slop_testbed$rack(
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            LivingEntity actor,
            float walk,
            float stride,
            float partial,
            float age,
            float yaw,
            float pitch,
            CallbackInfo info) {
        if (((RenderLayer<?, ?>) (Object) this).getParentModel() instanceof PlayerModel<?> model) {
            Props.wear(actor, model, partial, pose, buffers, light);
        }
    }
}
