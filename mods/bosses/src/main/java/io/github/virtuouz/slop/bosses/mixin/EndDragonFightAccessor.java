package io.github.virtuouz.slop.bosses.mixin;

import net.minecraft.world.level.dimension.end.DragonRespawnAnimation;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whether a dragon is being summoned, which the game doesn't say. */
@Mixin(EndDragonFight.class)
public interface EndDragonFightAccessor {
    @Accessor("respawnStage")
    DragonRespawnAnimation slop_bosses$respawnStage();
}
