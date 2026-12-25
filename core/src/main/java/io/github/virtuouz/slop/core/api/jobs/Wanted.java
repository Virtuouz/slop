package io.github.virtuouz.slop.core.api.jobs;

import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;

/** The usual reasons for a result to be out of date, for {@link Jobs.Builder#wanted}. */
public final class Wanted {
    private Wanted() {}

    /** While the entity is alive and in a world. */
    public static BooleanSupplier alive(Entity entity) {
        return () -> entity.isAlive() && !entity.isRemoved();
    }

    /** While the chunk is loaded. */
    public static BooleanSupplier loaded(ServerLevel level, ChunkPos chunk) {
        return () -> level.getChunkSource().hasChunk(chunk.x, chunk.z);
    }

    /** While the player is on the server. Dying and changing dimension don't end it. */
    public static BooleanSupplier online(ServerPlayer player) {
        return () -> player.server.getPlayerList().getPlayer(player.getUUID()) != null;
    }
}
