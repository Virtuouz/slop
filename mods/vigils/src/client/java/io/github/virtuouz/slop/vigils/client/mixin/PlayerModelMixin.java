package io.github.virtuouz.slop.vigils.client.mixin;

import io.github.virtuouz.slop.vigils.client.journey.ClientJourneys;
import io.github.virtuouz.slop.vigils.client.journey.Showing;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Comes after the poses of other mods, as nobody fights with arms of stone. */
@Mixin(value = PlayerModel.class, priority = 1500)
abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void slop_vigils$pose(
            LivingEntity entity,
            float walkPosition,
            float walkSpeed,
            float age,
            float headYaw,
            float headPitch,
            CallbackInfo info) {
        Showing now = ClientJourneys.of(entity);
        if (now != null) {
            now.pose((PlayerModel<?>) (Object) this);
        }
    }
}
