package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.pose.ThirdPerson;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Armor and other layers copy the model, so they follow. */
@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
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
}
