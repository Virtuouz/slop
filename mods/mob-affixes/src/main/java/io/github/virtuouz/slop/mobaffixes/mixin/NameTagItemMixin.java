package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.NameTagItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NameTagItem.class)
abstract class NameTagItemMixin {
    @WrapOperation(
            method = "interactLivingEntity",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;setCustomName(Lnet/minecraft/network/chat/Component;)V"))
    private void slop_mob_affixes$keepKeywords(
            LivingEntity entity, Component name, Operation<Void> original) {
        if (entity instanceof Mob mob && AffixedMobs.get(mob).tier() != Tier.NONE) {
            AffixedMobs.rename(mob, name);
        } else {
            original.call(entity, name);
        }
    }
}
