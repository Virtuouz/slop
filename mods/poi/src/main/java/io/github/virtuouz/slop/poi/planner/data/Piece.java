package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;

import java.util.List;
import java.util.Locale;

/**
 * A piece of furniture: where in a room it goes and the blocks it is built of. It is a {@code
 * piece} file together with the structure files it names.
 *
 * @param count how often it goes into one room
 * @param light whether it only is there for the light, and so is missing where it is dark
 * @param variants from the one that is liked best to the one that fits where no other does
 */
public record Piece(At at, IntRange count, boolean light, List<Variant> variants) {
    public Piece {
        variants = List.copyOf(variants);
    }

    /** The place in the room. A piece is built with its back to the north, a corner also west. */
    public enum At {
        WALL,
        CORNER,
        MIDDLE,
        CEILING,
        /** Anywhere on the floor. What nobody bumps into may also lie before a door. */
        FLOOR;

        static final Codec<At> CODEC =
                Codec.STRING
                        .validate(name ->
                                Checks.oneOf(
                                        name,
                                        List.of("wall", "corner", "middle", "ceiling", "floor"),
                                        "place"))
                        .xmap(
                                name -> valueOf(name.toUpperCase(Locale.ROOT)),
                                at -> at.name().toLowerCase(Locale.ROOT));
    }

    /**
     * One block of a variant, turned as it stands.
     *
     * @param id what the builder draws there, such as a block state
     * @param kind furniture, decor that nobody bumps into, or a chest with loot
     */
    public record Cell(int x, int y, int z, String id, Facing facing, Marker.Kind kind) {}

    /**
     * @param turns the cells for each quarter turn clockwise: none, one, two and three
     */
    public record Variant(int width, int height, int length, List<List<Cell>> turns) {
        public Variant {
            turns = List.copyOf(turns);
        }

        public int width(int turn) {
            return turn % 2 == 0 ? width : length;
        }

        public int length(int turn) {
            return turn % 2 == 0 ? length : width;
        }
    }

    /** The {@code piece} file itself. */
    public record File(At at, List<String> structures, IntRange count, boolean light) {
        public static final Codec<File> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.required(At.CODEC, "at").forGetter(File::at),
                                                Fields.required(
                                                                Fields.ID.listOf(
                                                                        1, Integer.MAX_VALUE),
                                                                "structures")
                                                        .forGetter(File::structures),
                                                Fields.optional(
                                                                IntRange.between(0, 64),
                                                                "count",
                                                                new IntRange(1, 1))
                                                        .forGetter(File::count),
                                                Fields.optional(Codec.BOOL, "light", false)
                                                        .forGetter(File::light))
                                        .apply(instance, File::new)));
    }
}
