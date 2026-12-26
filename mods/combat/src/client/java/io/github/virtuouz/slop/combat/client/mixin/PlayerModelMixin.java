package io.github.virtuouz.slop.combat.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.client.pose.Bodies;
import io.github.virtuouz.slop.combat.client.pose.ThirdPerson;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Armor and other layers copy the model, so they follow. */
@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void slop_combat$stand(
            LivingEntity entity,
            float walkPosition,
            float walkSpeed,
            float age,
            float headYaw,
            float headPitch,
            CallbackInfo info) {
        Bodies.stand(
                (PlayerModel<?>) (Object) this,
                entity,
                Math.clamp(age - entity.tickCount, 0.0F, 1.0F));
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void slop_combat$pose(
            LivingEntity entity,
            float walkPosition,
            float walkSpeed,
            float age,
            float headYaw,
            float headPitch,
            CallbackInfo info) {
        ThirdPerson.pose(
                (PlayerModel<?>) (Object) this,
                entity,
                Math.clamp(age - entity.tickCount, 0.0F, 1.0F));
    }

    @Inject(method = "translateToHand", at = @At("TAIL"))
    private void slop_combat$hand(HumanoidArm arm, PoseStack poseStack, CallbackInfo info) {
        PlayerModel<?> model = (PlayerModel<?>) (Object) this;
        Bending.follow(arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm, poseStack);
    }
}
