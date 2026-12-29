package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.impl.trait.Traits;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A metal may make all healing weaker, whatever it comes from. */
@Mixin(LivingEntity.class)
public abstract class HealMixin {
    @ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true)
    private float slopCore$traits(float health) {
        return (Object) this instanceof ServerPlayer player
                ? Traits.healed(player, health)
                : health;
    }
}
