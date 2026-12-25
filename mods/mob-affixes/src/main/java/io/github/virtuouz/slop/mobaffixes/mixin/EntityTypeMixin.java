package io.github.virtuouz.slop.mobaffixes.mixin;

import io.github.virtuouz.slop.mobaffixes.mob.SpawnEggs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Where every vanilla spawn egg spawns its mob. Ours give a tier. */
@Mixin(EntityType.class)
abstract class EntityTypeMixin {
    @Inject(
            method =
                    "spawn(Lnet/minecraft/server/level/ServerLevel;"
                            + "Lnet/minecraft/world/item/ItemStack;"
                            + "Lnet/minecraft/world/entity/player/Player;"
                            + "Lnet/minecraft/core/BlockPos;"
                            + "Lnet/minecraft/world/entity/MobSpawnType;ZZ)"
                            + "Lnet/minecraft/world/entity/Entity;",
            at = @At("HEAD"),
            cancellable = true)
    private void slop_mob_affixes$hatch(
            ServerLevel level,
            @Nullable ItemStack stack,
            @Nullable Player player,
            BlockPos pos,
            MobSpawnType spawnType,
            boolean alignPosition,
            boolean invertY,
            CallbackInfoReturnable<Entity> result) {
        if (stack == null) {
            return;
        }
        Optional<Tier> tier = SpawnEggs.tier(stack);
        if (tier.isPresent()) {
            result.setReturnValue(
                    SpawnEggs.hatch(
                            level,
                            (EntityType<?>) (Object) this,
                            stack,
                            player,
                            pos,
                            alignPosition,
                            invertY,
                            tier.get()));
        }
    }
}
