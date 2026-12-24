package io.github.virtuouz.slop.combat.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Accessor("attackStrengthTicker")
    void slop_combat$setAttackStrengthTicker(int ticks);

    @Accessor("lastHurt")
    float slop_combat$lastHurt();

    @Invoker("detectEquipmentUpdates")
    void slop_combat$updateEquipment();
}
