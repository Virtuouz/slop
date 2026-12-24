package io.github.virtuouz.slop.mobaffixes.mixin;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import net.minecraft.world.entity.projectile.ThrownPotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ThrownPotion.class)
abstract class ThrownPotionMixin {
    /** Water has no effect on a creeper, but it keeps a burnt out one cold. */
    @Inject(method = "applyWater", at = @At("TAIL"))
    private void slop_mob_affixes$splash(CallbackInfo info) {
        Behaviors.waterSplash((ThrownPotion) (Object) this);
    }
}
