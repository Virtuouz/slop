package io.github.virtuouz.slop.armor.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.armor.impl.trim.SculkKin;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** It leaves alone whom it takes for one of its own, and forgets that it was angry with them. */
@Mixin(Warden.class)
public abstract class WardenMixin {
    @ModifyReturnValue(method = "canTargetEntity", at = @At("RETURN"))
    private boolean slopArmor$kin(boolean target, Entity entity) {
        return target && !SculkKin.isKin(entity);
    }
}
