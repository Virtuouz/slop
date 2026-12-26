package io.github.virtuouz.slop.downed.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface LivingEntityInvoker {
    /** Uses up a totem if they hold one. Whether it saved them. */
    @Invoker("checkTotemDeathProtection")
    boolean slopDowned$totem(DamageSource source);
}
