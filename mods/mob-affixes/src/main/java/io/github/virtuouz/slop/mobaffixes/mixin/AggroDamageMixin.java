package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.mobaffixes.behavior.Aggro;
import io.github.virtuouz.slop.mobaffixes.behavior.Fight;
import io.github.virtuouz.slop.mobaffixes.mob.TierStats;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class AggroDamageMixin {
    /** Around everything else in it, as some of that asks how long the pause still is. */
    @WrapMethod(method = "hurt")
    private boolean slop_mob_affixes$pauseForEach(
            DamageSource source, float amount, Operation<Boolean> original) {
        return (Object) this instanceof Mob mob
                ? Fight.hit(mob, source, () -> original.call(source, amount))
                : original.call(source, amount);
    }

    /** Fabric's event gives damage before armor. This is the health that was really lost. */
    @WrapMethod(method = "actuallyHurt")
    private void slop_mob_affixes$measureDamage(
            DamageSource source, float amount, Operation<Void> original) {
        LivingEntity self = (LivingEntity) (Object) this;
        float before = self.getHealth() + self.getAbsorptionAmount();
        original.call(source, amount);
        if (self instanceof Mob mob && !mob.level().isClientSide) {
            Aggro.lost(mob, source, before - self.getHealth() - self.getAbsorptionAmount());
        }
    }

    /**
     * A boss whose health counts for more, for a group or because of Slop Combat, loses less of it.
     * After armor, so that armor doesn't count for more too.
     */
    @ModifyReturnValue(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"))
    private float slop_mob_affixes$toughness(float amount, DamageSource source) {
        return (Object) this instanceof Mob mob
                        && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                ? (float)
                        (amount / Fight.healthFactor(mob) / TierStats.combatToughness(mob, source))
                : amount;
    }

    /** Poison and wither damage don't say who caused them. */
    @ModifyReturnValue(
            method =
                    "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("RETURN"))
    private boolean slop_mob_affixes$rememberWhoseEffect(
            boolean added, MobEffectInstance effect, Entity by) {
        if (added && (Object) this instanceof Mob mob && !mob.level().isClientSide) {
            Aggro.afflicted(mob, effect, by);
        } else if (added && (Object) this instanceof ServerPlayer player) {
            Fight.given(player, effect, by);
        }
        return added;
    }
}
