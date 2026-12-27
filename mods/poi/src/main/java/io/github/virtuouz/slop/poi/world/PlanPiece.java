package io.github.virtuouz.slop.poi.world;

import com.mojang.serialization.DataResult;
import io.github.virtuouz.slop.poi.SlopPoi;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import org.jetbrains.annotations.Nullable;

/** A part of a place's outline. The first piece also keeps the {@link SavedPlace}. */
public final class PlanPiece extends StructurePiece {
    private static final String PLACE = "place";

    /** How far the game's own decoration reaches into the chunks beside, about. */
    private static final int SPILLED = 10;

    /** As read, so that a place this version can't read is saved again as it was. */
    @Nullable private final Tag saved;

    /** Null in every piece but the first, and if the saved place can't be read. */
    @Nullable private final Prepared place;

    PlanPiece(BoundingBox box, @Nullable SavedPlace place) {
        super(PoiWorld.PIECE, 0, box);
        this.saved =
                place == null
                        ? null
                        : SavedPlace.CODEC
                                .encodeStart(NbtOps.INSTANCE, place)
                                .getOrThrow(IllegalStateException::new);
        this.place = place == null ? null : Prepared.of(place);
    }

    PlanPiece(CompoundTag tag) {
        super(PoiWorld.PIECE, tag);
        this.saved = tag.get(PLACE);
        this.place = saved == null ? null : read(saved);
    }

    /** Null, and a line in the log, if it can't be read. */
    @Nullable
    private Prepared read(Tag tag) {
        String why;
        try {
            DataResult<SavedPlace> read = SavedPlace.CODEC.parse(NbtOps.INSTANCE, tag);
            // A partly read plan would build something else than what was started.
            if (read.result().isPresent()) {
                return Prepared.of(read.result().get());
            }
            why = read.error().map(DataResult.Error::message).orElse("unknown");
        } catch (RuntimeException e) {
            why = e.toString();
        }
        SlopPoi.LOGGER.warn(
                "A saved place at {} can't be read and is not built further: {}",
                boundingBox.getCenter(),
                why);
        return null;
    }

    /** Null in every piece but the first, and if the saved place can't be read. */
    @Nullable
    Prepared place() {
        return place;
    }

    /** The saved place, in the first piece; null in the others and if it can't be read. */
    @Nullable
    public SavedPlace saved() {
        return place == null ? null : place.saved();
    }

    /** Whether it is all of a place of parts, which shapes the land itself. */
    boolean large() {
        return place != null && place.saved().plan().grounds().isPresent();
    }

    /** What the game smooths the land around a structure by. */
    @Override
    public boolean isCloseToChunk(ChunkPos chunk, int distance) {
        return !large() && super.isCloseToChunk(chunk, distance);
    }

    @Override
    protected void addAdditionalSaveData(
            StructurePieceSerializationContext context, CompoundTag tag) {
        if (saved != null) {
            tag.put(PLACE, saved);
        }
    }

    /** Nothing: the whole place is built at once by {@link PoiStructure#afterPlace}. */
    @Override
    public void postProcess(
            WorldGenLevel level,
            StructureManager structures,
            ChunkGenerator generator,
            RandomSource random,
            BoundingBox chunk,
            ChunkPos chunkPos,
            BlockPos pivot) {}

    /** Builds the part of the place inside the chunk. */
    void build(WorldGenLevel level, BoundingBox chunk) {
        if (place == null) {
            return;
        }
        draw(level, chunk, false);
        if (large() && level instanceof WorldGenRegion) {
            mend(level, chunk);
        }
    }

    /**
     * Trees, basalt columns and pools of lava reach into the chunks beside the one they belong to.
     * Where such a chunk was built before this one was decorated, its margin is drawn again. No
     * player has been there: the game finishes a chunk only after those around it are decorated.
     */
    private void mend(WorldGenLevel level, BoundingBox chunk) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                BoundingBox beside = chunk.moved(16 * x, 0, 16 * z);
                BoundingBox margin =
                        new BoundingBox(
                                Math.max(beside.minX(), chunk.minX() - SPILLED),
                                chunk.minY(),
                                Math.max(beside.minZ(), chunk.minZ() - SPILLED),
                                Math.min(beside.maxX(), chunk.maxX() + SPILLED),
                                chunk.maxY(),
                                Math.min(beside.maxZ(), chunk.maxZ() + SPILLED));
                if ((x != 0 || z != 0)
                        && PoiStructure.reaches(boundingBox, margin)
                        && level.getChunk(beside.minX() >> 4, beside.minZ() >> 4)
                                .getPersistedStatus()
                                .isOrAfter(ChunkStatus.FEATURES)) {
                    draw(level, margin, true);
                }
            }
        }
    }

    private void draw(WorldGenLevel level, BoundingBox chunk, boolean again) {
        try {
            PoiWorld.BUILDER.build(place, new WorldCanvas(level, chunk, place.saved(), again));
        } catch (RuntimeException e) {
            SlopPoi.LOGGER.error(
                    "Could not build {} at {}", place.saved().plan().poi(), chunk.getCenter(), e);
        }
    }
}
