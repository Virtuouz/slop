package io.github.virtuouz.slop.core.api.gear.effect;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * One effect going off.
 *
 * @param owner holds the weapon; what the effect does counts as theirs
 * @param target the enemy, if the event has one
 * @param effect the ID of the effect
 * @param event what was fired
 * @param strength what the weapon's share pays for, in the effect's own unit
 * @param damage what the hit did, for hit events; else 0. For an effect that waited for a whole
 *     swing's worth of small blows, what a whole swing would have done
 * @param share how much of a whole swing's effect this one is. Whatever adds up, such as damage,
 *     healing or how long something lasts, is multiplied by it. {@code damage} already is
 */
public record EffectContext(
        ServerPlayer owner,
        Optional<LivingEntity> target,
        ResourceLocation effect,
        ResourceLocation event,
        double strength,
        float damage,
        double share) {
    /** One that counts whole. */
    public EffectContext(
            ServerPlayer owner,
            Optional<LivingEntity> target,
            ResourceLocation effect,
            ResourceLocation event,
            double strength,
            float damage) {
        this(owner, target, effect, event, strength, damage, 1);
    }

    /** The same effect going off on somebody else. */
    public EffectContext against(LivingEntity other) {
        return new EffectContext(owner, Optional.of(other), effect, event, strength, damage, share);
    }
}
