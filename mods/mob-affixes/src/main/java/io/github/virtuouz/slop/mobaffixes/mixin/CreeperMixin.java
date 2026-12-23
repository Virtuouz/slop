package io.github.virtuouz.slop.mobaffixes.mixin;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Creeper.class)
abstract class CreeperMixin {
    @Inject(method = "explodeCreeper", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$replaceBlast(CallbackInfo info) {
        Creeper creeper = (Creeper) (Object) this;
        if (!creeper.level().isClientSide) {
            Behaviors.forEach(
                    creeper,
                    (behavior, values) -> {
                        if (behavior.replaceBlast(creeper, values)) {
                            info.cancel();
                        }
                    });
        }
    }

    @Inject(
            method = "explodeCreeper",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/monster/Creeper;spawnLingeringCloud()V"))
    private void slop_mob_affixes$afterBlast(CallbackInfo info) {
        Creeper creeper = (Creeper) (Object) this;
        if (AffixedMobs.get(creeper).tier() == Tier.NONE) {
            return;
        }
        // The game leaves a cloud of the creeper's effects, which would hand players the ones its
        // keywords gave it. Those are the hidden ones.
        for (MobEffectInstance effect : List.copyOf(creeper.getActiveEffects())) {
            if (!effect.isVisible()) {
                creeper.removeEffect(effect.getEffect());
            }
        }
        Behaviors.forEach(creeper, (behavior, values) -> behavior.onBlast(creeper, values));
    }
}
