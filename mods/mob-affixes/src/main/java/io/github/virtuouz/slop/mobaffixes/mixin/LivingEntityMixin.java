package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.MobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.github.virtuouz.slop.mobaffixes.mob.TierStats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    /** Fabric can only cancel damage, not change it. */
    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float slop_mob_affixes$scaleDamage(float amount, DamageSource source) {
        return TierStats.scaleDamage(source, amount);
    }

    @ModifyReturnValue(method = "getExperienceReward", at = @At("RETURN"))
    private int slop_mob_affixes$bonusXp(int xp) {
        if ((Object) this instanceof Mob mob) {
            MobAffixes affixes = AffixedMobs.get(mob);
            if (affixes.tier() != Tier.NONE && !affixes.summoned()) {
                return (int)
                        Math.round(
                                xp * SlopMobAffixes.CONFIG.get().tiers().bonusXp(affixes.tier()));
            }
        }
        return xp;
    }

    /** The game logs the death of every named mob. Skip those that only have our name. */
    @ModifyExpressionValue(
            method = "die",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/LivingEntity;hasCustomName()Z"))
    private boolean slop_mob_affixes$logOnlyGivenNames(boolean named) {
        if (named && (Object) this instanceof Mob mob) {
            MobAffixes affixes = AffixedMobs.get(mob);
            return affixes.tier() == Tier.NONE || affixes.givenName().isPresent();
        }
        return named;
    }
}
