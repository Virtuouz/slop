package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.api.scene.step.DragonFightEnded;
import io.github.virtuouz.slop.core.impl.DragonMemory;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the world's memory that the dragon died. */
@Mixin(EndDragonFight.class)
abstract class EndDragonFightMixin {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private BlockPos origin;
    @Shadow @Final private ServerBossEvent dragonEvent;
    @Shadow private boolean previouslyKilled;
    @Shadow private UUID dragonUUID;

    // Before the game notes that a dragon has been killed.
    @Inject(method = "setDragonKilled", at = @At("HEAD"))
    private void slop$remember(EnderDragon dragon, CallbackInfo info) {
        if (dragon.getUUID().equals(dragonUUID)) {
            DragonMemory.died(level, dragon, dragonEvent.getPlayers(), !previouslyKilled);
            DragonFightEnded.happened(level, origin, !previouslyKilled);
        }
    }
}
