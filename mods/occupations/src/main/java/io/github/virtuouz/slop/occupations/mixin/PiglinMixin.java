package io.github.virtuouz.slop.occupations.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.occupations.impl.Occupied;
import io.github.virtuouz.slop.occupations.skill.Skill;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Piglins like crossbows and gold so much that a guard would soon stand there without a sword. */
@Mixin(Piglin.class)
abstract class PiglinMixin {
    @ModifyReturnValue(method = "removeWhenFarAway", at = @At("RETURN"))
    private boolean slop_occupations$onDuty(boolean may) {
        return may && !Occupied.hasSkill((Mob) (Object) this, Skill.Type.DUTY);
    }

    @ModifyReturnValue(
            method =
                    "canReplaceCurrentItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("RETURN"))
    private boolean slop_occupations$keepWeapon(boolean may, ItemStack found, ItemStack current) {
        return may && !Occupied.wouldGiveUpWeapon((Mob) (Object) this, found, current);
    }
}
