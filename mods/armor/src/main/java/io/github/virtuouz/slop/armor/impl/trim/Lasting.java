package io.github.virtuouz.slop.armor.impl.trim;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** How long effects last on somebody with trims. */
public final class Lasting {
    private Lasting() {}

    /** What this creature gets instead of the effect that is given to it. */
    public static MobEffectInstance given(
            LivingEntity to, MobEffectInstance effect, Entity source) {
        if (to.level().isClientSide) {
            return effect;
        }
        return to instanceof ServerPlayer player
                ? Host.lengthen(player, Ward.shorten(player, effect, source))
                : Ward.shorten(to, effect, source);
    }

    /** A copy, as one instance may be meant for several creatures. */
    static MobEffectInstance times(MobEffectInstance effect, double factor) {
        return new MobEffectInstance(
                effect.getEffect(),
                effect.mapDuration(ticks -> Math.max(1, (int) Math.round(ticks * factor))),
                effect.getAmplifier(),
                effect.isAmbient(),
                effect.isVisible(),
                effect.showIcon());
    }
}
