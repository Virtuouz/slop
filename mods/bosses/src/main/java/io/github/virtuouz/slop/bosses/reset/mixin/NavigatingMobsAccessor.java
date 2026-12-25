package io.github.virtuouz.slop.bosses.reset.mixin;

import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerLevel.class)
public interface NavigatingMobsAccessor {
    @Accessor("navigatingMobs")
    Set<Mob> slopBosses$navigatingMobs();
}
