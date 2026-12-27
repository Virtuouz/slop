package io.github.virtuouz.slop.core.api.placed;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.LongStream;

/** The marks of one chunk: a bit for each block of each section that has any. */
public final class PlacedRecord {
    private static final int LONGS = 16 * 16 * 16 / Long.SIZE;

    private final Int2ObjectAVLTreeMap<long[]> sections = new Int2ObjectAVLTreeMap<>();

    private record Section(int y, LongStream bits) {
        static final Codec<Section> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.INT.fieldOf("y").forGetter(Section::y),
                                        Codec.LONG_STREAM.fieldOf("bits").forGetter(Section::bits))
                                .apply(i, Section::new));
    }

    static final Codec<PlacedRecord> CODEC =
            Section.CODEC.listOf().xmap(PlacedRecord::of, PlacedRecord::sections);

    private static PlacedRecord of(List<Section> saved) {
        PlacedRecord record = new PlacedRecord();
        for (Section section : saved) {
            long[] bits = section.bits().toArray();
            if (bits.length == LONGS) {
                record.sections.put(section.y(), bits);
            }
        }
        return record;
    }

    private List<Section> sections() {
        List<Section> saved = new ArrayList<>(sections.size());
        for (Int2ObjectMap.Entry<long[]> entry : sections.int2ObjectEntrySet()) {
            saved.add(new Section(entry.getIntKey(), LongStream.of(entry.getValue().clone())));
        }
        return saved;
    }

    private static int index(int x, int y, int z) {
        return (y & 15) << 8 | (z & 15) << 4 | (x & 15);
    }

    boolean get(int x, int y, int z) {
        long[] bits = sections.get(y >> 4);
        int index = index(x, y, z);
        return bits != null && (bits[index >> 6] & 1L << index) != 0;
    }

    /** Returns whether something changed. */
    boolean set(int x, int y, int z, boolean value) {
        long[] bits = sections.get(y >> 4);
        if (bits == null) {
            if (!value) {
                return false;
            }
            bits = new long[LONGS];
            sections.put(y >> 4, bits);
        }
        int index = index(x, y, z);
        long before = bits[index >> 6];
        long after = value ? before | 1L << index : before & ~(1L << index);
        if (after == before) {
            return false;
        }
        bits[index >> 6] = after;
        if (after == 0 && isBlank(bits)) {
            sections.remove(y >> 4);
        }
        return true;
    }

    private static boolean isBlank(long[] bits) {
        for (long word : bits) {
            if (word != 0) {
                return false;
            }
        }
        return true;
    }

    boolean isEmpty() {
        return sections.isEmpty();
    }
}
