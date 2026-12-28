package io.github.virtuouz.slop.occupations.mixin;

import io.github.virtuouz.slop.occupations.impl.Chances;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The one place that every new entity passes and that knows it is new. Mods that give mobs a tier
 * do so at the beginning of this method. This comes after them, whichever mod is loaded first, and
 * before players are told about the mob.
 */
@Mixin(PersistentEntitySectionManager.class)
abstract class PersistentEntitySectionManagerMixin {
    @Inject(
            method = "addEntity(Lnet/minecraft/world/level/entity/EntityAccess;Z)Z",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/entity/EntitySectionStorage;getOrCreateSection(J)Lnet/minecraft/world/level/entity/EntitySection;"))
    private void slop_occupations$chooseForNewMobs(
            EntityAccess entity, boolean fromDisk, CallbackInfoReturnable<Boolean> info) {
        if (!fromDisk && entity instanceof Mob mob && mob.level() instanceof ServerLevel level) {
            Chances.onFirstSpawn(level, mob);
        }
    }
}
