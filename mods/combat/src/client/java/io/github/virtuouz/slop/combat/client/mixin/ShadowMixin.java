package io.github.virtuouz.slop.combat.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.Bodies;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A body that is drawn beside its player has its shadow under it. */
@Mixin(EntityRenderDispatcher.class)
abstract class ShadowMixin {
    @WrapOperation(
            method = "render",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;renderShadow(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/Entity;FFLnet/minecraft/world/level/LevelReader;F)V"))
    private void slop_combat$follow(
            PoseStack poseStack,
            MultiBufferSource buffers,
            Entity entity,
            float strength,
            float partialTick,
            LevelReader level,
            float size,
            Operation<Void> original) {
        Vec3 shift = Bodies.shift(entity, partialTick);
        poseStack.pushPose();
        poseStack.translate(shift.x, shift.y, shift.z);
        original.call(poseStack, buffers, entity, strength, partialTick, level, size);
        poseStack.popPose();
    }
}
