package io.github.virtuouz.slop.core.mixin;

import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whether the player is breaking a block. */
@Mixin(ServerPlayerGameMode.class)
public interface GameModeAccessor {
    @Accessor("isDestroyingBlock")
    boolean slopCore$mining();
}
