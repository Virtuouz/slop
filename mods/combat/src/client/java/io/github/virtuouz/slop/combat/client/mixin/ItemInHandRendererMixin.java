package io.github.virtuouz.slop.combat.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.FirstPerson;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
    @Shadow
    private void renderPlayerArm(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            float lowered,
            float swing,
            HumanoidArm arm) {}

    @WrapOperation(
            method = "renderHandsWithItems",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderArmWithItem(Lnet/minecraft/client/player/AbstractClientPlayer;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void slop_combat$pose(
            ItemInHandRenderer renderer,
            AbstractClientPlayer player,
            float partialTick,
            float pitch,
            InteractionHand hand,
            float swing,
            ItemStack stack,
            float lowered,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            Operation<Void> original) {
        if (io.github.virtuouz.slop.combat.impl.weapon.Torn.hidden(
                player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand))) return;
        FirstPerson.render(
                player,
                partialTick,
                hand,
                stack,
                lowered,
                poseStack,
                buffers,
                light,
                (from, arm) -> renderPlayerArm(poseStack, buffers, light, from, 0, arm),
                () ->
                        original.call(
                                renderer,
                                player,
                                partialTick,
                                pitch,
                                hand,
                                swing,
                                stack,
                                lowered,
                                poseStack,
                                buffers,
                                light));
    }
}
