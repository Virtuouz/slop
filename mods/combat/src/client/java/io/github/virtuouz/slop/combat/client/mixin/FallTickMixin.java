package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.pose.Falls;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Interpolate the owner's flight and resize the client box at phase boundaries. */
@Mixin(LivingEntity.class)
abstract class FallTickMixin {
    // Vanilla starts a full stride even on a stationary victim. Keep the real gait
    // under the hit reaction so a second contact cannot kick both feet apart.
    @ModifyArg(
            method = "handleDamageEvent",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/WalkAnimationState;setSpeed(F)V"),
            index = 0)
    private float slop_combat$keepStride(float speed) {
        LivingEntity body = (LivingEntity) (Object) this;
        return Falls.supported(body) ? body.walkAnimation.speed() : speed;
    }

    @Unique private boolean slop_combat$low;
    @Unique private int slop_combat$step;

    @Inject(method = "tick", at = @At("TAIL"))
    private void slop_combat$follow(CallbackInfo info) {
        LivingEntity body = (LivingEntity) (Object) this;
        if (body instanceof LocalPlayer)
            slop_combat$step = Knockdown.follow(body, slop_combat$step);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void slop_combat$size(CallbackInfo info) {
        LivingEntity body = (LivingEntity) (Object) this;
        if (slop_combat$low != Knockdown.low(body)) {
            slop_combat$low = !slop_combat$low;
            body.refreshDimensions();
        }
    }
}
