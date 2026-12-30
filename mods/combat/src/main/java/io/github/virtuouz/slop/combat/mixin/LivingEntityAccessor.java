package io.github.virtuouz.slop.combat.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Accessor("DATA_HEALTH_ID")
    static EntityDataAccessor<Float> slop_combat$health() {
        throw new AssertionError();
    }

    @Accessor("attackStrengthTicker")
    void slop_combat$setAttackStrengthTicker(int ticks);

    @Accessor("lastHurt")
    float slop_combat$lastHurt();

    @Accessor("lastHurt")
    void slop_combat$setLastHurt(float amount);

    @Invoker("detectEquipmentUpdates")
    void slop_combat$updateEquipment();
}
