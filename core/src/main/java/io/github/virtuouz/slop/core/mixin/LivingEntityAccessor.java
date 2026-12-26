package io.github.virtuouz.slop.core.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** For effect damage, which must not change the hit protection, and for each player's own. */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Accessor("lastHurt")
    float slopCore$lastHurt();

    @Accessor("lastHurt")
    void slopCore$setLastHurt(float amount);
}
