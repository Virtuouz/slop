package io.github.virtuouz.slop.weapons.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** For effect damage, which must not change the hit protection. */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Accessor("lastHurt")
    float slopWeapons$lastHurt();

    @Accessor("lastHurt")
    void slopWeapons$setLastHurt(float amount);
}
