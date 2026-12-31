package io.github.virtuouz.slop.testbed.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.testbed.CostumeCloth;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(CapeLayer.class)
abstract class ClothLayerMixin
        extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    ClothLayerMixin(
            RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @WrapMethod(
            method =
                    "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V")
    private void slop_testbed$cloth(
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            AbstractClientPlayer actor,
            float walk,
            float speed,
            float partial,
            float age,
            float yaw,
            float pitch,
            Operation<Void> original) {
        if (!CostumeCloth.draw(actor, getParentModel(), partial, pose, buffers, light))
            original.call(pose, buffers, light, actor, walk, speed, partial, age, yaw, pitch);
    }
}
