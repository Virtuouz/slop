package io.github.virtuouz.slop.core.mixin;

import java.util.Set;
import net.minecraft.world.level.storage.loot.LootContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Which tables a loot context is in, the outermost first. */
@Mixin(LootContext.class)
public interface LootContextAccessor {
    @Accessor("visitedElements")
    Set<LootContext.VisitedEntry<?>> slopCore$visited();
}
