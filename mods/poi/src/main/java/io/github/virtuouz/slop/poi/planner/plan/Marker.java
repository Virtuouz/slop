package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * A place for something that goes into a room.
 *
 * @param id what goes there: a piece, a loot table, a mob or what a boss slot asks for
 */
public record Marker(Kind kind, String id, Pos pos, Facing facing, int spot) {
    /** A fire against a wall, above which the outside may put a chimney. */
    public static final String FIREPLACE = "slop_poi:fireplace";

    public enum Kind {
        FURNITURE,
        LOOT,
        MOB,
        BOSS,
        /** Carpets, hanging lamps and the like, which are in nobody's way. */
        DECOR;
    }

    /** How many numbers a marker is saved as: what and which way it is, x, y, z and its spot. */
    private static final int NUMBERS = 5;

    private record Packed(List<String> ids, IntStream data) {}

    /**
     * All markers of a plan, saved as each id once and a few numbers for every marker. A furnished
     * place has many hundreds, mostly of the same few ids.
     */
    static final Codec<List<Marker>> LIST_CODEC =
            RecordCodecBuilder.<Packed>create(instance ->
                            instance.group(
                                            Codec.STRING
                                                    .listOf()
                                                    .fieldOf("ids")
                                                    .forGetter(Packed::ids),
                                            Codec.INT_STREAM
                                                    .fieldOf("data")
                                                    .forGetter(Packed::data))
                                    .apply(instance, Packed::new))
                    .flatXmap(Marker::unpack, markers -> DataResult.success(pack(markers)));

    private static Packed pack(List<Marker> markers) {
        Map<String, Integer> ids = new LinkedHashMap<>();
        int[] data = new int[markers.size() * NUMBERS];
        int at = 0;
        for (Marker marker : markers) {
            int id = ids.computeIfAbsent(marker.id, key -> ids.size());
            data[at++] = id << 8 | marker.kind.ordinal() << 4 | marker.facing.ordinal();
            data[at++] = marker.pos.x();
            data[at++] = marker.pos.y();
            data[at++] = marker.pos.z();
            data[at++] = marker.spot;
        }
        return new Packed(List.copyOf(ids.keySet()), IntStream.of(data));
    }

    private static DataResult<List<Marker>> unpack(Packed packed) {
        int[] data = packed.data.toArray();
        if (data.length % NUMBERS != 0) {
            return DataResult.error(() -> "markers are cut off");
        }
        List<Marker> markers = new ArrayList<>();
        for (int at = 0; at < data.length; at += NUMBERS) {
            int id = data[at] >>> 8;
            int kind = data[at] >> 4 & 15;
            int facing = data[at] & 15;
            if (id >= packed.ids.size()
                    || kind >= Kind.values().length
                    || facing >= Facing.values().length) {
                return DataResult.error(() -> "a marker names nothing known");
            }
            markers.add(
                    new Marker(
                            Kind.values()[kind],
                            packed.ids.get(id),
                            new Pos(data[at + 1], data[at + 2], data[at + 3]),
                            Facing.values()[facing],
                            data[at + 4]));
        }
        return DataResult.success(List.copyOf(markers));
    }
}
