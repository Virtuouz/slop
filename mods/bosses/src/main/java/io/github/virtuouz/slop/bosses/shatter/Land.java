package io.github.virtuouz.slop.bosses.shatter;

import io.github.virtuouz.slop.bosses.SlopBosses;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

/** The blocks of a part as they stood. What isn't in here was air. */
final class Land {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    /** 16 blocks each way. A cell is a place in the palette, whose first is air. */
    static final class Section {
        private final List<BlockState> palette = new ArrayList<>(List.of(AIR));
        private final Object2IntOpenHashMap<BlockState> places = new Object2IntOpenHashMap<>();
        private final short[] cells = new short[4096];
        // Which of them are missing in the world now.
        private final BitSet taken = new BitSet();

        void set(int cell, BlockState state) {
            if (state.isAir()) {
                cells[cell] = 0;
                return;
            }
            int place = places.getOrDefault(state, -1);
            if (place < 0) {
                place = palette.size();
                palette.add(state);
                places.put(state, place);
            }
            cells[cell] = (short) place;
        }

        BlockState get(int cell) {
            return palette.get(cells[cell]);
        }

        void take(int cell, boolean on) {
            taken.set(cell, on);
        }
    }

    private final Long2ObjectMap<Section> sections = new Long2ObjectOpenHashMap<>();
    // The marks of blocks that somebody was seen placing.
    private final LongArrayList placed = new LongArrayList();
    private final Set<ChunkPos> strange = new HashSet<>();
    private final Set<String> unknown = new TreeSet<>();
    private int blocks;

    static int cell(int x, int y, int z) {
        return (y & 15) << 8 | (z & 15) << 4 | x & 15;
    }

    private static long key(int x, int y, int z) {
        return BlockPos.asLong(x >> 4, y >> 4, z >> 4);
    }

    void set(BlockPos pos, BlockState state, boolean byPlayer) {
        sections.computeIfAbsent(key(pos.getX(), pos.getY(), pos.getZ()), key -> new Section())
                .set(cell(pos.getX(), pos.getY(), pos.getZ()), state);
        blocks++;
        if (byPlayer) {
            placed.add(pos.asLong());
        }
    }

    /** This, or air, stands there now and is to come back instead. */
    void change(BlockPos pos, BlockState state, boolean byPlayer) {
        Section changed = section(pos.getX(), pos.getY(), pos.getZ());
        if (changed != null) {
            changed.take(cell(pos.getX(), pos.getY(), pos.getZ()), false);
        }
        if (!get(pos).isAir()) {
            blocks--;
        }
        placed.rem(pos.asLong());
        if (!state.isAir()) {
            set(pos, state, byPlayer);
        } else if (section(pos.getX(), pos.getY(), pos.getZ()) != null) {
            section(pos.getX(), pos.getY(), pos.getZ())
                    .set(cell(pos.getX(), pos.getY(), pos.getZ()), AIR);
        }
    }

    /** Whether one of its blocks is still there, or there again. */
    boolean stands(BlockPos pos) {
        Section section = section(pos.getX(), pos.getY(), pos.getZ());
        int cell = cell(pos.getX(), pos.getY(), pos.getZ());
        return section != null && !section.get(cell).isAir() && !section.taken.get(cell);
    }

    /** Looks at a chunk that a crash may have left half broken. */
    void compare(LevelChunk chunk) {
        for (int index = 0; index < chunk.getSectionsCount(); index++) {
            int y = chunk.getSectionYFromSectionIndex(index);
            Section was = sections.get(BlockPos.asLong(chunk.getPos().x, y, chunk.getPos().z));
            if (was == null) {
                continue;
            }
            var now = chunk.getSection(index);
            for (int cell = 0; cell < was.cells.length; cell++) {
                if (now.getBlockState(cell & 15, cell >> 8, cell >> 4 & 15) != was.get(cell)) {
                    was.take(cell, true);
                }
            }
        }
    }

    /** Whether a block in this chunk has a name that nobody knows, as its mod is gone. */
    boolean isStrange(ChunkPos chunk) {
        return strange.contains(chunk);
    }

    void strange(ChunkPos chunk, String name) {
        strange.add(chunk);
        if (unknown.add(name)) {
            SlopBosses.LOGGER.error("There is no block {}", name);
        }
    }

    /** The names that nobody knows. */
    Set<String> unknown() {
        return unknown;
    }

    /** Then those blocks are air. */
    void giveUp() {
        strange.clear();
        unknown.clear();
    }

    Set<ChunkPos> strange() {
        return strange;
    }

    /** The section around a place, or null if nothing stood there. */
    @Nullable
    Section section(int x, int y, int z) {
        return sections.get(key(x, y, z));
    }

    BlockState get(BlockPos pos) {
        Section section = section(pos.getX(), pos.getY(), pos.getZ());
        return section == null ? AIR : section.get(cell(pos.getX(), pos.getY(), pos.getZ()));
    }

    int blocks() {
        return blocks;
    }

    /** The places in a chunk whose blocks somebody was seen placing. */
    List<BlockPos> placedIn(ChunkPos chunk) {
        List<BlockPos> found = new ArrayList<>();
        for (int i = 0; i < placed.size(); i++) {
            BlockPos pos = BlockPos.of(placed.getLong(i));
            if (pos.getX() >> 4 == chunk.x && pos.getZ() >> 4 == chunk.z) {
                found.add(pos);
            }
        }
        return found;
    }

    void save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (var entry : sections.long2ObjectEntrySet()) {
            Section section = entry.getValue();
            CompoundTag saved = new CompoundTag();
            saved.putLong("at", entry.getLongKey());
            ListTag palette = new ListTag();
            section.palette.forEach(state -> palette.add(NbtUtils.writeBlockState(state)));
            saved.put("palette", palette);
            byte[] cells = new byte[section.cells.length * 2];
            for (int i = 0; i < section.cells.length; i++) {
                cells[i * 2] = (byte) (section.cells[i] >> 8);
                cells[i * 2 + 1] = (byte) section.cells[i];
            }
            saved.putByteArray("cells", cells);
            list.add(saved);
        }
        tag.put("sections", list);
        tag.putLongArray("placed", placed.toLongArray());
        tag.putInt("blocks", blocks);
    }

    static Land load(CompoundTag tag, HolderGetter<Block> known, int version) {
        Land land = new Land();
        for (Tag entry : tag.getList("sections", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            Section section = new Section();
            section.palette.clear();
            for (Tag state : saved.getList("palette", Tag.TAG_COMPOUND)) {
                CompoundTag named = Upgrade.state((CompoundTag) state, version);
                if (!Upgrade.known(named)) {
                    long at = saved.getLong("at");
                    land.strange(
                            new ChunkPos(BlockPos.getX(at), BlockPos.getZ(at)),
                            named.getString("Name"));
                }
                section.palette.add(NbtUtils.readBlockState(known, named));
            }
            for (int i = 1; i < section.palette.size(); i++) {
                section.places.put(section.palette.get(i), i);
            }
            byte[] cells = saved.getByteArray("cells");
            for (int i = 0; i < section.cells.length; i++) {
                section.cells[i] = (short) (cells[i * 2] << 8 | cells[i * 2 + 1] & 255);
                if (section.cells[i] < 0 || section.cells[i] >= section.palette.size()) {
                    throw new IllegalStateException("a block without a name");
                }
            }
            land.sections.put(saved.getLong("at"), section);
        }
        land.placed.addElements(0, tag.getLongArray("placed"));
        land.blocks = tag.getInt("blocks");
        return land;
    }
}
