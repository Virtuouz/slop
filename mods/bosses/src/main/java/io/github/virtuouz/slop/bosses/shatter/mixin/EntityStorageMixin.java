package io.github.virtuouz.slop.bosses.shatter.mixin;

import io.github.virtuouz.slop.bosses.shatter.IslandBreaks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import net.minecraft.world.level.entity.ChunkEntities;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The same for entities, which the game saves apart from their chunk. */
@Mixin(EntityStorage.class)
abstract class EntityStorageMixin {
    @Shadow @Final private ServerLevel level;

    @Inject(method = "storeEntities", at = @At("HEAD"), cancellable = true)
    private void slopBosses$beforeSave(ChunkEntities<Entity> entities, CallbackInfo info) {
        if (!IslandBreaks.beforeSave(level, entities.getPos(), entities.getEntities().toList())) {
            // The disk is full or broken. What it has now fits together, and this wouldn't.
            info.cancel();
        }
    }
}
