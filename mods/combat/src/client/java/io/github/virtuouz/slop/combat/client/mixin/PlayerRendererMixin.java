package io.github.virtuouz.slop.combat.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.Bodies;
import io.github.virtuouz.slop.combat.client.pose.ThirdPerson;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
abstract class PlayerRendererMixin {
    @Inject(
            method =
                    "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
            at = @At("TAIL"))
    private void slop_combat$tumble(
            AbstractClientPlayer player,
            PoseStack poseStack,
            float bob,
            float bodyYaw,
            float partialTick,
            float scale,
            CallbackInfo info) {
        ThirdPerson.tumble(player, poseStack, bodyYaw, partialTick);
        Bodies.turn(player, poseStack, bodyYaw, partialTick);
    }

    @Inject(
            method =
                    "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
            at = @At("HEAD"))
    private void slop_combat$placed(
            AbstractClientPlayer player,
            PoseStack poseStack,
            float bob,
            float bodyYaw,
            float partialTick,
            float scale,
            CallbackInfo info) {
        Bodies.placed(poseStack);
    }

    /** The name goes along with the body. The shadow does in {@link ShadowMixin}. */
    @ModifyReturnValue(
            method =
                    "getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;",
            at = @At("RETURN"))
    private Vec3 slop_combat$shift(
            Vec3 offset,
            @Local(argsOnly = true) AbstractClientPlayer player,
            @Local(argsOnly = true) float partialTick) {
        Vec3 shift = Bodies.shift(player, partialTick);
        return shift == Vec3.ZERO ? offset : offset.add(shift);
    }

    @Inject(method = "renderHand", at = @At("HEAD"))
    private void slop_combat$bareArm(CallbackInfo info) {
        ThirdPerson.handOnly(true);
    }

    @Inject(method = "renderHand", at = @At("RETURN"))
    private void slop_combat$bareArmDone(CallbackInfo info) {
        ThirdPerson.handOnly(false);
    }
}
