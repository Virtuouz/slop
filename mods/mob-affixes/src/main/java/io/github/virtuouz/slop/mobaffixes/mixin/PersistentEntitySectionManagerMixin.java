package io.github.virtuouz.slop.mobaffixes.mixin;

import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fabric's entity load event fires for new and saved entities alike, and after players are told
 * about the mob. This is the one place that every new entity passes and knows the difference.
 */
@Mixin(PersistentEntitySectionManager.class)
abstract class PersistentEntitySectionManagerMixin {
    @Inject(
            method = "addEntity(Lnet/minecraft/world/level/entity/EntityAccess;Z)Z",
            at = @At("HEAD"))
    private void slop_mob_affixes$rollNewMobs(
            EntityAccess entity, boolean fromDisk, CallbackInfoReturnable<Boolean> info) {
        if (!fromDisk && entity instanceof Mob mob) {
            AffixedMobs.onFirstSpawn(mob);
        }
    }
}
