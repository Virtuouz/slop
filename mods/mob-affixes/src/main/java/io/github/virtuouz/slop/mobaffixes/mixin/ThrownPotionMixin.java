package io.github.virtuouz.slop.mobaffixes.mixin;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ThrownPotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ThrownPotion.class)
abstract class ThrownPotionMixin {
    /** Water has no effect on a creeper, but it keeps a burnt out one cold. */
    @Inject(method = "applyWater", at = @At("TAIL"))
    private void slop_mob_affixes$splashWater(CallbackInfo info) {
        Behaviors.waterSplash((ThrownPotion) (Object) this);
    }

    /** Nothing says whom a potion reached, so this asks by the game's own rule. */
    @Inject(method = "applySplash", at = @At("TAIL"))
    private void slop_mob_affixes$tellThrower(CallbackInfo info) {
        ThrownPotion potion = (ThrownPotion) (Object) this;
        if (potion.getOwner() instanceof Mob thrower) {
            for (LivingEntity victim :
                    potion.level()
                            .getEntitiesOfClass(
                                    LivingEntity.class,
                                    potion.getBoundingBox().inflate(4, 2, 4),
                                    other ->
                                            other != thrower
                                                    && other.isAffectedByPotions()
                                                    && potion.distanceToSqr(other) < 16)) {
                Behaviors.splashed(thrower, victim);
            }
        }
    }
}
