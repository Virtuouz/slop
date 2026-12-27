package io.github.virtuouz.slop.bosses.mixin;

import io.github.virtuouz.slop.bosses.celophane.CelophaneArrival;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tell Celophane after the core remembers the dragon and fires scene triggers. */
@Mixin(value = EndDragonFight.class, priority = 1100)
abstract class EndDragonFightMixin {
    @Shadow @Final private ServerLevel level;
    @Shadow private boolean previouslyKilled;
    @Shadow private UUID dragonUUID;

    // Before the game notes that a dragon has been killed.
    @Inject(method = "setDragonKilled", at = @At("HEAD"))
    private void slop$fightEnded(EnderDragon dragon, CallbackInfo info) {
        if (dragon.getUUID().equals(dragonUUID)) {
            CelophaneArrival.dragonDied(level, !previouslyKilled);
        }
    }
}
