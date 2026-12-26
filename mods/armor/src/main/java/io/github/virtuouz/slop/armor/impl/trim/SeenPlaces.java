package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.LongStream;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.jetbrains.annotations.Nullable;

/**
 * Which structures a player has been to, saved with them. Everybody's are kept, so that a compass
 * doesn't lead somebody home who puts the trim on later.
 */
public final class SeenPlaces {
    // Beyond these the oldest are forgotten.
    private static final int MOST = 4096;
    // Whoever stands in front of the door has seen it.
    private static final int NEAR = 6;

    /** By dimension, the chunks in which the structures begin, oldest first. */
    private record Seen(ResourceKey<Level> dimension, long[] chunks) {
        private static final Codec<Seen> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceKey.codec(Registries.DIMENSION)
                                                .fieldOf("dimension")
                                                .forGetter(Seen::dimension),
                                        Codec.LONG_STREAM
                                                .xmap(LongStream::toArray, LongStream::of)
                                                .fieldOf("chunks")
                                                .forGetter(Seen::chunks))
                                .apply(i, Seen::new));
    }

    private static AttachmentType<List<Seen>> type;

    private SeenPlaces() {}

    static void register() {
        type =
                AttachmentRegistry.create(
                        SlopArmor.id("seen_places"),
                        builder -> builder.persistent(Seen.CODEC.listOf()).copyOnDeath());
    }

    /** The chunks in which the structures begin that this player has been to in this dimension. */
    public static LongSet of(ServerPlayer player, ResourceKey<Level> dimension) {
        LongSet chunks = new LongOpenHashSet();
        for (Seen seen : player.getAttachedOrElse(type, List.of())) {
            if (seen.dimension.equals(dimension)) {
                chunks.addAll(LongOpenHashSet.of(seen.chunks));
            }
        }
        return chunks;
    }

    public static void add(ServerPlayer player, ResourceKey<Level> dimension, ChunkPos chunk) {
        List<Seen> all = new ArrayList<>(player.getAttachedOrElse(type, List.of()));
        long[] before = {};
        for (Seen seen : all) {
            if (seen.dimension.equals(dimension)) {
                before = seen.chunks;
            }
        }
        long added = chunk.toLong();
        if (LongStream.of(before).anyMatch(each -> each == added)) {
            return;
        }
        long[] now =
                LongStream.concat(
                                LongStream.of(before).skip(Math.max(0, before.length + 1 - MOST)),
                                LongStream.of(added))
                        .toArray();
        all.removeIf(seen -> seen.dimension.equals(dimension));
        all.add(new Seen(dimension, now));
        player.setAttached(type, List.copyOf(all));
    }

    /** Notes the structures this player is in. Loads nothing. */
    static void look(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos at = player.blockPosition();
        ChunkAccess here = chunk(level, new ChunkPos(at));
        if (here == null || !here.hasAnyStructureReferences()) {
            return;
        }
        here.getAllReferences()
                .forEach((structure, chunks) ->
                        chunks.forEach((long key) -> {
                            ChunkPos chunk = new ChunkPos(key);
                            StructureStart start = start(level, structure, chunk);
                            if (start != null
                                    && start.getBoundingBox().inflatedBy(NEAR).isInside(at)) {
                                add(player, level.dimension(), chunk);
                            }
                        }));
    }

    /** The structure that begins in this chunk, or null if there is none or nobody loaded it. */
    @Nullable
    static StructureStart start(ServerLevel level, Structure structure, ChunkPos at) {
        ChunkAccess chunk = chunk(level, at);
        StructureStart start = chunk == null ? null : chunk.getStartForStructure(structure);
        return start == null || !start.isValid() ? null : start;
    }

    /**
     * The chunk if it is there already. The usual ways would wait for one that is just being made,
     * or not give one at the edge of what is loaded.
     */
    @Nullable
    static ChunkAccess chunk(ServerLevel level, ChunkPos at) {
        return level.getChunkSource().getChunkForLighting(at.x, at.z) instanceof ChunkAccess chunk
                ? chunk
                : null;
    }
}
