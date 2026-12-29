package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Fabric's entity load event fires for new and saved entities alike, and after players are told
 * about the mob. This is the one place that every new entity passes and knows the difference.
 */
@Mixin(PersistentEntitySectionManager.class)
abstract class PersistentEntitySectionManagerMixin {
    // Replace the argument before UUID registration. Only one entity ever enters the section.
    @WrapMethod(method = "addEntity(Lnet/minecraft/world/level/entity/EntityAccess;Z)Z")
    private boolean slop_mob_affixes$rollNewMobs(
            EntityAccess entity, boolean fromDisk, Operation<Boolean> original) {
        EntityAccess added =
                !fromDisk && entity instanceof Mob mob ? AffixedMobs.onFirstSpawn(mob) : entity;
        return original.call(added, fromDisk);
    }
}
