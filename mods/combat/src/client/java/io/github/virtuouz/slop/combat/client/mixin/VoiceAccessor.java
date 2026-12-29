package io.github.virtuouz.slop.combat.client.mixin;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** How somebody cries, to know it from other sounds beside them. */
@Mixin(LivingEntity.class)
public interface VoiceAccessor {
    @Nullable
    @Invoker("getHurtSound")
    SoundEvent slop_combat$hurtSound(DamageSource source);

    @Nullable
    @Invoker("getDeathSound")
    SoundEvent slop_combat$deathSound();
}
