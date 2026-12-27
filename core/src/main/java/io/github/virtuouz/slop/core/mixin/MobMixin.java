package io.github.virtuouz.slop.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.core.impl.fortune.SpawnReasons;
import io.github.virtuouz.slop.core.impl.gear.GearDraws;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The draw of what a mob came with, as it drops. What a player gave it never draws. And how it came
 * into the world, which the game itself forgets.
 */
@Mixin(Mob.class)
public abstract class MobMixin {
    @Inject(method = "finalizeSpawn", at = @At("HEAD"))
    private void slopCore$spawned(
            ServerLevelAccessor level,
            DifficultyInstance difficulty,
            MobSpawnType reason,
            @Nullable SpawnGroupData group,
            CallbackInfoReturnable<SpawnGroupData> callback) {
        SpawnReasons.set((Mob) (Object) this, reason);
    }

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
