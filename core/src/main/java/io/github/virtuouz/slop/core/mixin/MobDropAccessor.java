package io.github.virtuouz.slop.core.mixin;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Mob.class)
public interface MobDropAccessor {
    @Invoker("getEquipmentDropChance")
    float slopCore$dropChance(EquipmentSlot slot);
}
