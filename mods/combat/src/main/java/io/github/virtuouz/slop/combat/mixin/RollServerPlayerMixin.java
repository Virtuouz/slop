package io.github.virtuouz.slop.combat.mixin;

import io.github.virtuouz.slop.combat.impl.EvadeGrant;
import io.github.virtuouz.slop.combat.impl.Rolls;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class RollServerPlayerMixin implements EvadeGrant.Immunity {
    @Shadow private int spawnInvulnerableTime;
    @Unique private DamageSource slop_combat$probe;

    @Override
    public boolean slop_combat$checking(DamageSource source) {
        return slop_combat$probe == source;
    }

    /** Ask the ordinary question with just our own answer withheld. Never simulate hurt. */
    @Override
    public boolean slop_combat$otherwiseImmune(DamageSource source) {
        DamageSource previous = slop_combat$probe;
        slop_combat$probe = source;
        try {
            return spawnInvulnerableTime > 0
                    || ((ServerPlayer) (Object) this).isInvulnerableTo(source);
        } finally {
            slop_combat$probe = previous;
        }
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void slop_combat$intercept(
            DamageSource source, float amount, CallbackInfoReturnable<Boolean> result) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && Rolls.protects(player)) {
            Rolls.intercepted(player, "damage");
            EvadeGrant.contact(player, source, amount);
            result.setReturnValue(false);
        }
    }
}
