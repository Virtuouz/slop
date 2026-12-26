package io.github.virtuouz.slop.armor.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The strength of the last hit, up to which others do nothing for a moment. */
@Mixin(LivingEntity.class)
public interface HitProtection {
    @Accessor("lastHurt")
    float slopArmor$lastHurt();

    @Accessor("lastHurt")
    void slopArmor$setLastHurt(float amount);
}
