package io.github.virtuouz.slop.occupations.mixin;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Mob.class)
public interface MobAccessor {
    @Accessor("goalSelector")
    GoalSelector slop_occupations$goals();

    @Accessor("targetSelector")
    GoalSelector slop_occupations$targets();

    @Invoker("getEquipmentDropChance")
    float slop_occupations$dropChance(EquipmentSlot slot);
}
