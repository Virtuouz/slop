package io.github.virtuouz.slop.biomes.growth;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Where structures are or will be, of the game, of data packs and of Slop POI. It counts each room
 * and not the whole structure, so what lies deep below keeps nothing from growing above.
 */
final class Buildings {
    /** A chunk may look for structures so many chunks away. */
    private static final int SEEN = 8;

    private static final int MARGIN = 1;

    private final List<BoundingBox> rooms = new ArrayList<>();

    /** Those in the chunk at the middle and beside it. */
    static Buildings around(LevelReader level, ChunkPos middle) {
        LongSet starts = new LongOpenHashSet();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                // Not every structure that a neighbor knows of is near enough to be seen from here.
                for (LongSet some :
                        level.getChunk(middle.x + x, middle.z + z, ChunkStatus.STRUCTURE_REFERENCES)
                                .getAllReferences()
                                .values()) {
                    for (LongIterator each = some.iterator(); each.hasNext(); ) {
                        long start = each.nextLong();
                        if (middle.getChessboardDistance(new ChunkPos(start)) <= SEEN) {
                            starts.add(start);
                        }
                    }
                }
            }
        }
        Buildings found = new Buildings();
        starts.forEach(start -> found.add(level, new ChunkPos(start)));
        return found;
    }

    /**
     * Those within one chunk less than can be seen from here, for things that the chunks around
     * this one write together. All of them see at least these.
     */
    static Buildings seenByAll(LevelReader level, ChunkPos middle) {
        Buildings found = new Buildings();
        for (int x = 1 - SEEN; x < SEEN; x++) {
            for (int z = 1 - SEEN; z < SEEN; z++) {
                found.add(level, new ChunkPos(middle.x + x, middle.z + z));
            }
        }
        return found;
    }

    private void add(LevelReader level, ChunkPos pos) {
        ChunkAccess chunk = level.getChunk(pos.x, pos.z, ChunkStatus.STRUCTURE_STARTS);
        for (StructureStart start : chunk.getAllStarts().values()) {
            if (start.isValid()) {
                for (StructurePiece piece : start.getPieces()) {
                    rooms.add(piece.getBoundingBox().inflatedBy(MARGIN));
                }
            }
        }
    }

    boolean touch(BoundingBox box) {
        for (BoundingBox room : rooms) {
            if (room.intersects(box)) {
                return true;
            }
        }
        return false;
    }

    boolean contain(int x, int y, int z) {
        for (BoundingBox room : rooms) {
            if (room.isInside(x, y, z)) {
                return true;
            }
        }
        return false;
    }
}
