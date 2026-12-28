package io.github.virtuouz.slop.combat.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where a player was put, as long as their game hasn't answered. */
@Mixin(ServerGamePacketListenerImpl.class)
public interface MovePacketAccessor {
    @Nullable
    @Accessor("awaitingPositionFromClient")
    Vec3 slop_combat$awaits();
}
