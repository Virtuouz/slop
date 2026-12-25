package io.github.virtuouz.slop.armor.client.mixin;

import io.github.virtuouz.slop.armor.impl.gem.Asleep;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Coffin Sleep: stiff and straight, with the arms crossed on the chest. */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
    @Shadow public boolean crouching;
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart hat;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;

    private static final String SETUP =
            "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V";

    @Inject(method = SETUP, at = @At("HEAD"))
    private void slopArmor$straight(
            LivingEntity entity,
            float swing,
            float amount,
            float age,
            float yaw,
            float pitch,
            CallbackInfo info) {
        if (entity instanceof Player player && Asleep.is(player)) {
            crouching = false;
        }
    }

    @Inject(method = SETUP, at = @At("TAIL"))
    private void slopArmor$stiff(
            LivingEntity entity,
            float swing,
            float amount,
            float age,
            float yaw,
            float pitch,
            CallbackInfo info) {
        if (!(entity instanceof Player player) || !Asleep.is(player)) {
            return;
        }
        head.setRotation(-0.12F, 0, 0);
        hat.copyFrom(head);
        rightArm.setRotation(-0.95F, -0.75F, 0);
        leftArm.setRotation(-1.1F, 0.75F, 0);
        rightLeg.setRotation(0, 0, 0);
        leftLeg.setRotation(0, 0, 0);
    }
}
