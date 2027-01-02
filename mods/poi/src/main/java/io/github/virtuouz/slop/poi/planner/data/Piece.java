package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A piece of furniture: where in a room it goes and the blocks it is built of. It is a {@code
 * piece} file together with the structure files it names.
 *
 * @param count how often it goes into one room
 * @param light whether it only is there for the light, and so is missing where it is dark
 * @param keep whether it is there whatever happened to the place, and nothing takes it out of the
 *     way
 * @param variants from the one that is liked best to the one that fits where no other does
 */
public record Piece(
        At at,
        IntRange count,
        boolean light,
        boolean keep,
        List<Variant> variants,
        List<Fill> fill) {
    public Piece {
        variants = List.copyOf(variants);
        fill = List.copyOf(fill);
    }

    public Piece(At at, IntRange count, boolean light, List<Variant> variants) {
        this(at, count, light, false, variants, List.of());
    }

    /** What the file says, with the structures it names. */
    public static Piece of(File file, List<Variant> variants) {
        return new Piece(file.at(), file.count(), file.light(), file.keep(), variants, file.fill());
    }

    /**
     * Containers of the piece that have something in them. Without this only a chest on the floor
     * has; a barrel is a barrel.
     *
     * @param block which of its blocks, such as {@code minecraft:barrel}
     * @param theme the file whose loot is in it; without one, what the room has
     * @param table a loot table instead of a theme
     * @param trial what a trial spawner does, which is filled with a fight
     * @param chance how likely each of them is filled; an empty one still stands there
     * @param most how many of one piece at most
     */
    public record Fill(
            String block,
            Optional<String> theme,
            Optional<String> table,
            Optional<String> trial,
            double chance,
            int most) {
        static final Codec<Fill> CODEC =
                Fields.strict(
                                RecordCodecBuilder.<Fill>mapCodec(instance ->
                                        instance.group(
                                                        Fields.required(Fields.ID, "block")
                                                                .forGetter(Fill::block),
                                                        Fields.named(Fields.ID, "theme")
                                                                .optionalFieldOf("theme")
                                                                .forGetter(Fill::theme),
                                                        Fields.named(Fields.ID, "table")
                                                                .optionalFieldOf("table")
                                                                .forGetter(Fill::table),
                                                        Fields.named(Fields.ID, "trial")
                                                                .optionalFieldOf("trial")
                                                                .forGetter(Fill::trial),
                                                        Fields.optional(
                                                                        Codec.doubleRange(0, 1),
                                                                        "chance",
                                                                        1.0)
                                                                .forGetter(Fill::chance),
                                                        Fields.optional(
                                                                        Codec.intRange(1, 64),
                                                                        "most",
                                                                        64)
                                                                .forGetter(Fill::most))
                                                .apply(instance, Fill::new)))
                        .validate(fill ->
                                fill.theme.isPresent() && fill.table.isPresent()
                                        ? DataResult.error(() -> "theme, table: only one of them")
                                        : DataResult.success(fill))
                        .validate(fill ->
                                fill.block.equals(Trial.SPAWNER) != fill.trial.isPresent()
                                        ? DataResult.error(() ->
                                                "trial: a trial spawner has one, nothing else")
                                        : DataResult.success(fill));

        /** The same with the table its theme gives. */
        public Fill with(LootTheme of) {
            return new Fill(
                    block,
                    Optional.empty(),
                    Optional.of(of.of(block.contains("chest"))),
                    Optional.empty(),
                    chance,
                    most);
        }

        /** Whether it speaks of this block state. */
        public boolean of(String state) {
            return state.equals(block) || state.startsWith(block + "[");
        }
    }

    /**
     * Where somebody stands, marked in the structure by a structure block in data mode.
     *
     * @param who the mob, or the room's own
     * @param role what is there; for the key it is no mob, but the place where it hangs
     */
    public record Post(int x, int y, int z, Facing facing, Optional<String> who, Role role) {
        /** As the structure block says it. */
        public enum Role {
            GUARD,
            CAPTIVE,
            KEY
        }

        public boolean captive() {
            return role == Role.CAPTIVE;
        }
    }

    /** The place in the room. A piece is built with its back to the north, a corner also west. */
    public enum At {
        WALL,
        CORNER,
        MIDDLE,
        CEILING,
        /** Anywhere on the floor. What nobody bumps into may also lie before a door. */
        FLOOR,
        /**
         * Not in a room but on the land around the house, and larger. Its front is to the south.
         */
        OUTSIDE;

        static final Codec<At> CODEC =
                Codec.STRING
                        .validate(name ->
                                Checks.oneOf(
                                        name,
                                        List.of(
                                                "wall", "corner", "middle", "ceiling", "floor",
                                                "outside"),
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
     * @param posts who stands in it, for each turn
     */
    public record Variant(
            int width, int height, int length, List<List<Cell>> turns, List<List<Post>> posts) {
        public Variant {
            turns = List.copyOf(turns);
            posts = List.copyOf(posts);
        }

        public Variant(int width, int height, int length, List<List<Cell>> turns) {
            this(width, height, length, turns, List.of(List.of(), List.of(), List.of(), List.of()));
        }

        public int width(int turn) {
            return turn % 2 == 0 ? width : length;
        }

        public int length(int turn) {
            return turn % 2 == 0 ? length : width;
        }
    }

    /** The {@code piece} file itself. */
    public record File(
            At at,
            List<String> structures,
            IntRange count,
            boolean light,
            boolean keep,
            List<Fill> fill) {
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
                                                        .forGetter(File::light),
                                                Fields.optional(Codec.BOOL, "keep", false)
                                                        .forGetter(File::keep),
                                                Fields.optional(
                                                                Fill.CODEC.listOf(),
                                                                "fill",
                                                                List.of())
                                                        .forGetter(File::fill))
                                        .apply(instance, File::new)));
    }
}
