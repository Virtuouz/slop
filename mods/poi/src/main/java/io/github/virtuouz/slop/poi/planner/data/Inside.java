package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;

/**
 * The {@code inside} of a {@code room} file: what is in it besides its pieces.
 *
 * @param loot the tables of its chests; without any, the history's are used
 * @param guards how many mobs are in it
 * @param mobs who they are; without any, the history's mobs
 * @param carpet the block laid from the door to the first piece
 * @param boss what the room keeps space for if it is the goal
 * @param clear how many blocks inside each door nothing stands on
 * @param theme the loot theme that gives {@code loot} and {@code small} if they aren't there
 * @param small the table of filled barrels and the like that name none
 * @param captives who is held where a piece has a place for a captive
 */
public record Inside(
        List<Loot> loot,
        IntRange guards,
        List<Mob> mobs,
        Optional<String> carpet,
        Optional<Boss> boss,
        int clear,
        Optional<String> theme,
        Optional<String> small,
        List<Mob> captives) {
    public static final Inside NOTHING =
            new Inside(
                    List.of(),
                    new IntRange(0, 0),
                    List.of(),
                    Optional.empty(),
                    Optional.empty(),
                    1,
                    Optional.empty(),
                    Optional.empty(),
                    List.of());

    public Inside {
        loot = List.copyOf(loot);
        mobs = List.copyOf(mobs);
        captives = List.copyOf(captives);
    }

    /** The same with what its theme gives. */
    public Inside with(LootTheme of) {
        return new Inside(
                loot.isEmpty() ? List.of(new Loot(of.table(), 0, 1)) : loot,
                guards,
                mobs,
                carpet,
                boss,
                clear,
                theme,
                small.or(() -> Optional.of(of.of(false))),
                captives);
    }

    /**
     * @param minDepth used from this depth on, 0 to 1; of the tables that may be used, those that
     *     ask for the most depth win
     */
    public record Loot(String id, double minDepth, int weight) {
        static final Codec<Loot> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.required(Fields.ID, "id")
                                                        .forGetter(Loot::id),
                                                Fields.optional(
                                                                Codec.doubleRange(0, 1),
                                                                "min_depth",
                                                                0.0)
                                                        .forGetter(Loot::minDepth),
                                                Fields.optional(
                                                                Codec.intRange(1, 1_000_000),
                                                                "weight",
                                                                1)
                                                        .forGetter(Loot::weight))
                                        .apply(instance, Loot::new)));
    }

    /**
     * @param dimensions the only dimensions it is found in, or empty for all
     */
    public record Mob(String id, int weight, List<String> dimensions) {
        static final Codec<Mob> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.required(Fields.ID, "id").forGetter(Mob::id),
                                                Fields.optional(
                                                                Codec.intRange(1, 1_000_000),
                                                                "weight",
                                                                1)
                                                        .forGetter(Mob::weight),
                                                Fields.optional(
                                                                Fields.ID.listOf(),
                                                                "dimensions",
                                                                List.of())
                                                        .forGetter(Mob::dimensions))
                                        .apply(instance, Mob::new)));
    }

    /**
     * The free floor and height a boss needs; the id is what another mod is asked for.
     *
     * @param anywhere whether it waits in every room of the kind, not only in the goal
     */
    public record Boss(String id, int width, int length, int height, boolean anywhere) {
        public Boss(String id, int width, int length, int height) {
            this(id, width, length, height, false);
        }

        static final Codec<Boss> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.required(Fields.ID, "id")
                                                        .forGetter(Boss::id),
                                                Fields.required(Codec.intRange(1, 15), "width")
                                                        .forGetter(Boss::width),
                                                Fields.required(Codec.intRange(1, 15), "length")
                                                        .forGetter(Boss::length),
                                                Fields.required(Codec.intRange(1, 15), "height")
                                                        .forGetter(Boss::height),
                                                Fields.optional(Codec.BOOL, "anywhere", false)
                                                        .forGetter(Boss::anywhere))
                                        .apply(instance, Boss::new)));
    }

    public static final Codec<Inside> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.optional(Loot.CODEC.listOf(), "loot", List.of())
                                                    .forGetter(Inside::loot),
                                            Fields.optional(
                                                            IntRange.between(0, 64),
                                                            "guards",
                                                            new IntRange(0, 0))
                                                    .forGetter(Inside::guards),
                                            Fields.optional(Mob.CODEC.listOf(), "mobs", List.of())
                                                    .forGetter(Inside::mobs),
                                            Fields.named(Fields.ID, "carpet")
                                                    .optionalFieldOf("carpet")
                                                    .forGetter(Inside::carpet),
                                            Fields.named(Boss.CODEC, "boss")
                                                    .optionalFieldOf("boss")
                                                    .forGetter(Inside::boss),
                                            Fields.optional(Codec.intRange(1, 3), "clear", 1)
                                                    .forGetter(Inside::clear),
                                            Fields.named(Fields.ID, "theme")
                                                    .optionalFieldOf("theme")
                                                    .forGetter(Inside::theme),
                                            Fields.named(Fields.ID, "small")
                                                    .optionalFieldOf("small")
                                                    .forGetter(Inside::small),
                                            Fields.optional(
                                                            Mob.CODEC.listOf(),
                                                            "captives",
                                                            List.of())
                                                    .forGetter(Inside::captives))
                                    .apply(instance, Inside::new)));
}
