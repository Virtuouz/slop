package io.github.virtuouz.slop.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.core.impl.gear.GearDraws;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The draw of what a mob came with, as it drops. What a player gave it never draws. */
@Mixin(Mob.class)
public abstract class MobMixin {
    @WrapOperation(
            method = "dropCustomDeathLoot",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/Mob;spawnAtLocation(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity slopCore$draw(
            Mob mob,
            ItemStack stack,
            Operation<ItemEntity> original,
            // Kept without loss: the mob picked it up, or was given it.
            @Local(ordinal = 1) boolean preserved) {
        if (!preserved) {
            GearDraws.dropped(mob, stack);
        }
        return original.call(mob, stack);
    }
}
