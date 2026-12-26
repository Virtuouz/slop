package io.github.virtuouz.slop.bosses.shatter;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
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
import org.jetbrains.annotations.Nullable;

/** The blocks of a part as they stood. What isn't in here was air. */
final class Land {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    /** 16 blocks each way. A cell is a place in the palette, whose first is air. */
    static final class Section {
        private final List<BlockState> palette = new ArrayList<>(List.of(AIR));
        private final Object2IntOpenHashMap<BlockState> places = new Object2IntOpenHashMap<>();
        private final short[] cells = new short[4096];

        void set(int cell, BlockState state) {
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
    }

    private final Long2ObjectMap<Section> sections = new Long2ObjectOpenHashMap<>();
    // The marks of blocks that somebody was seen placing.
    private final LongArrayList placed = new LongArrayList();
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

    static Land load(CompoundTag tag, HolderGetter<Block> known) {
        Land land = new Land();
        for (Tag entry : tag.getList("sections", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            Section section = new Section();
            section.palette.clear();
            for (Tag state : saved.getList("palette", Tag.TAG_COMPOUND)) {
                section.palette.add(NbtUtils.readBlockState(known, (CompoundTag) state));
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
