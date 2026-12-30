package io.github.virtuouz.slop.combat.mixin;

import io.github.virtuouz.slop.combat.impl.EvadeGrant;
import io.github.virtuouz.slop.combat.impl.Rolls;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A rolling player takes no damage but what gets past everything, the void and {@code /kill}.
 * Turned away this early, a hit has no knockback, sound or armor wear either.
 */
@Mixin(Player.class)
abstract class RollPlayerMixin {
    @Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
    private void slop_combat$rollKeepsDamageOff(
            DamageSource source, CallbackInfoReturnable<Boolean> result) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && !((Object) this instanceof EvadeGrant.Immunity check
                        && check.slop_combat$checking(source))
                && Rolls.protects((Player) (Object) this)) {
            Rolls.intercepted((Player) (Object) this, "damage");
            result.setReturnValue(true);
        }
    }
}
