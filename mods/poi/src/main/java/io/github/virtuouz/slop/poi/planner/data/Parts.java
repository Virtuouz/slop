package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * A {@code parts} file: a large place made of buildings around a yard, how they lie to each other
 * and what joins them. Everything is said as seen by someone who stands before the way in: width is
 * from left to right, length from front to back.
 *
 * @param storey blocks from one floor to the next, the same in every part, so that floors meet
 * @param yard the open ground that the parts stand on
 * @param wall around the yard, with parts standing in it
 * @param parts by the names that the file gives them
 * @param joins ways between parts beyond the one that every part has
 * @param rules for rooms of any part, held against the map of the whole place
 * @param land how the land is made to fit
 * @param entrance the part with the way in
 * @param goal the part whose goal is that of the place
 */
public record Parts(
        int storey,
        Yard yard,
        Optional<Wall> wall,
        Map<String, Part> parts,
        List<Join> joins,
        List<Purpose.Added> rules,
        Land land,
        String entrance,
        String goal) {

    public enum Ground {
        /** One height; the land is cut and filled for it. */
        LEVEL,
        /** Follows the land, a block up or down at a time, and each part has its own height. */
        SLOPE;

        static final Codec<Ground> CODEC = word(Ground.class, "ground");
    }

    /**
     * @param room the type of room it counts as
     * @param margin the fewest blocks between a part that stands in it and its edge
     */
    public record Yard(String room, Ground ground, int margin) {
        static final Codec<Yard> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.required(Fields.ID, "room")
                                                        .forGetter(Yard::room),
                                                Fields.optional(
                                                                Ground.CODEC,
                                                                "ground",
                                                                Ground.LEVEL)
                                                        .forGetter(Yard::ground),
                                                Fields.optional(Codec.intRange(0, 32), "margin", 4)
                                                        .forGetter(Yard::margin))
                                        .apply(instance, Yard::new)));
    }

    /**
     * @param walk the type of room that the way along its top counts as; without one it is solid
     * @param storey the storey of its parts that its top is level with
     */
    public record Wall(Optional<String> walk, int storey, int thick) {
        /** A rail on both sides and a block to walk on. */
        private static final int NARROWEST_WALK = 3;

        static final Codec<Wall> CODEC =
                Fields.strict(
                                RecordCodecBuilder.<Wall>mapCodec(instance ->
                                        instance.group(
                                                        Fields.ID
                                                                .optionalFieldOf("walk")
                                                                .forGetter(Wall::walk),
                                                        Fields.optional(
                                                                        Codec.intRange(1, 4),
                                                                        "storey",
                                                                        1)
                                                                .forGetter(Wall::storey),
                                                        Fields.optional(
                                                                        Codec.intRange(1, 9),
                                                                        "thick",
                                                                        5)
                                                                .forGetter(Wall::thick))
                                                .apply(instance, Wall::new)))
                        .validate(wall ->
                                wall.walk.isEmpty() || wall.thick >= NARROWEST_WALK
                                        ? DataResult.success(wall)
                                        : DataResult.error(() ->
                                                "thick: a wall with a walk is at least "
                                                        + NARROWEST_WALK));
    }

    public enum At {
        /** One in each corner of the wall. */
        CORNERS,
        /** In the wall, on one side of it. */
        WALL,
        YARD,
        /** Anywhere in the yard where there is room, as many as {@code count} says. */
        SCATTER,
        BESIDE,
        ABOVE,
        BELOW;

        static final Codec<At> CODEC = word(At.class, "at");
    }

    public enum Side {
        FRONT,
        LEFT,
        RIGHT,
        BACK;

        static final Codec<Side> CODEC = word(Side.class, "side");
    }

    /**
     * Where a part lies.
     *
     * @param of the part it is beside, above or below
     * @param across from 0, left, to 1, right, within what it lies in or by
     * @param deep from 0, front, to 1, back
     * @param storey beside a part: the storey of that one that its entrance is level with
     * @param from the part it is entered from, if that isn't the one it lies by
     */
    public record Lie(
            At at,
            Optional<String> of,
            Side side,
            double across,
            double deep,
            int storey,
            Optional<String> from) {
        static final Codec<Lie> CODEC =
                Fields.strict(
                                RecordCodecBuilder.<Lie>mapCodec(instance ->
                                        instance.group(
                                                        Fields.required(At.CODEC, "at")
                                                                .forGetter(Lie::at),
                                                        Codec.STRING
                                                                .optionalFieldOf("of")
                                                                .forGetter(Lie::of),
                                                        Fields.optional(
                                                                        Side.CODEC,
                                                                        "side",
                                                                        Side.FRONT)
                                                                .forGetter(Lie::side),
                                                        Fields.optional(
                                                                        Codec.doubleRange(0, 1),
                                                                        "across",
                                                                        0.5)
                                                                .forGetter(Lie::across),
                                                        Fields.optional(
                                                                        Codec.doubleRange(0, 1),
                                                                        "deep",
                                                                        0.5)
                                                                .forGetter(Lie::deep),
                                                        Fields.optional(
                                                                        Codec.intRange(-8, 16),
                                                                        "storey",
                                                                        0)
                                                                .forGetter(Lie::storey),
                                                        Codec.STRING
                                                                .optionalFieldOf("from")
                                                                .forGetter(Lie::from))
                                                .apply(instance, Lie::new)))
                        .validate(lie ->
                                lie.byAnother() == lie.of.isPresent()
                                        ? DataResult.success(lie)
                                        : DataResult.error(() ->
                                                "of: needed for beside, above and below, and only"
                                                        + " for them"));

        public boolean byAnother() {
            return at == At.BESIDE || at == At.ABOVE || at == At.BELOW;
        }

        public boolean onWall() {
            return at == At.CORNERS || at == At.WALL;
        }
    }

    /**
     * One building, planned like a place of its own that fills its ground plan.
     *
     * @param like another part whose size it takes, for wings that match
     * @param count how many there are; only scattered ones can be more than one
     * @param top the type of room its flat roof counts as; without one nobody gets up there
     * @param look the kind its volume has, for a style to tell parts apart; its name if left out
     */
    public record Part(
            String purpose,
            Size size,
            Floors floors,
            Lie place,
            Optional<String> like,
            IntRange count,
            Optional<String> top,
            Optional<String> look) {
        static final Codec<Part> CODEC =
                Fields.strict(
                                RecordCodecBuilder.<Part>mapCodec(instance ->
                                        instance.group(
                                                        Fields.required(Fields.ID, "purpose")
                                                                .forGetter(Part::purpose),
                                                        Fields.required(Size.FLAT, "size")
                                                                .forGetter(Part::size),
                                                        Fields.optional(
                                                                        Floors.CODEC,
                                                                        "floors",
                                                                        Floors.NOTHING)
                                                                .forGetter(Part::floors),
                                                        Fields.required(Lie.CODEC, "place")
                                                                .forGetter(Part::place),
                                                        Codec.STRING
                                                                .optionalFieldOf("like")
                                                                .forGetter(Part::like),
                                                        Fields.optional(
                                                                        IntRange.between(0, 32),
                                                                        "count",
                                                                        ONE)
                                                                .forGetter(Part::count),
                                                        Fields.ID
                                                                .optionalFieldOf("top")
                                                                .forGetter(Part::top),
                                                        Codec.STRING
                                                                .optionalFieldOf("look")
                                                                .forGetter(Part::look))
                                                .apply(instance, Part::new)))
                        .validate(part ->
                                part.place.at == At.SCATTER || part.count.equals(ONE)
                                        ? DataResult.success(part)
                                        : DataResult.error(
                                                () -> "count: only for a part that is scattered"));
    }

    private static final IntRange ONE = new IntRange(1, 1);

    /**
     * One more way between two parts, if a place for it is found.
     *
     * @param mark {@code open}, {@code secret} or {@code shortcut}, which opens from {@code from}
     */
    public record Join(String from, String to, String mark, double chance) {
        private static final List<String> MARKS = List.of("open", "secret", "shortcut");

        static final Codec<Join> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.required(Codec.STRING, "from")
                                                        .forGetter(Join::from),
                                                Fields.required(Codec.STRING, "to")
                                                        .forGetter(Join::to),
                                                Fields.optional(
                                                                Codec.STRING.validate(mark ->
                                                                        Checks.oneOf(
                                                                                mark, MARKS,
                                                                                "mark")),
                                                                "mark",
                                                                "open")
                                                        .forGetter(Join::mark),
                                                Fields.optional(
                                                                Codec.doubleRange(0, 1),
                                                                "chance",
                                                                1.0)
                                                        .forGetter(Join::chance))
                                        .apply(instance, Join::new)));
    }

    /**
     * How the land around the place is cut and filled.
     *
     * @param mostMoved blocks that may be cut away and filled in together; where it would take
     *     more, the place isn't built
     * @param headroom free height over every building
     * @param rim about how far out from the place the land is shaped until it is as it was
     */
    public record Land(int mostMoved, int headroom, int rim) {
        static final Land USUAL = new Land(400_000, 8, 14);

        static final Codec<Land> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.optional(
                                                                Codec.intRange(0, 4_000_000),
                                                                "most_moved",
                                                                USUAL.mostMoved)
                                                        .forGetter(Land::mostMoved),
                                                Fields.optional(
                                                                Codec.intRange(0, 64),
                                                                "headroom",
                                                                USUAL.headroom)
                                                        .forGetter(Land::headroom),
                                                Fields.optional(
                                                                Codec.intRange(4, 20),
                                                                "rim",
                                                                USUAL.rim)
                                                        .forGetter(Land::rim))
                                        .apply(instance, Land::new)));
    }

    /** How many blocks below the floor of its yard the place can reach. */
    public int depth() {
        Map<String, Integer> lowest = new java.util.HashMap<>();
        int deepest = 0;
        for (Map.Entry<String, Part> entry : parts.entrySet()) {
            Part part = entry.getValue();
            int by = part.place.of().map(name -> lowest.getOrDefault(name, 0)).orElse(0);
            int floor =
                    switch (part.place.at()) {
                        case BELOW -> by - 1;
                        case BESIDE -> part.place.storey();
                        default -> 0;
                    };
            int low = floor - part.floors.down().max();
            lowest.put(entry.getKey(), low);
            deepest = Math.min(deepest, low);
        }
        return -deepest * storey;
    }

    public static final Codec<Parts> CODEC =
            Fields.strict(
                            RecordCodecBuilder.<Parts>mapCodec(instance ->
                                    instance.group(
                                                    Fields.optional(
                                                                    Codec.intRange(4, 12),
                                                                    "storey",
                                                                    6)
                                                            .forGetter(Parts::storey),
                                                    Fields.required(Yard.CODEC, "yard")
                                                            .forGetter(Parts::yard),
                                                    Wall.CODEC
                                                            .optionalFieldOf("wall")
                                                            .forGetter(Parts::wall),
                                                    Fields.required(
                                                                    Codec.unboundedMap(
                                                                            Codec.STRING,
                                                                            Part.CODEC),
                                                                    "parts")
                                                            .forGetter(Parts::parts),
                                                    Fields.optional(
                                                                    Join.CODEC.listOf(),
                                                                    "joins",
                                                                    List.of())
                                                            .forGetter(Parts::joins),
                                                    Fields.optional(
                                                                    Purpose.Added.CODEC.listOf(),
                                                                    "rules",
                                                                    List.of())
                                                            .forGetter(Parts::rules),
                                                    Fields.optional(Land.CODEC, "land", Land.USUAL)
                                                            .forGetter(Parts::land),
                                                    Fields.required(Codec.STRING, "entrance")
                                                            .forGetter(Parts::entrance),
                                                    Fields.required(Codec.STRING, "goal")
                                                            .forGetter(Parts::goal))
                                            .apply(instance, Parts::new)))
                    .validate(Parts::fits);

    /** Every name has to be that of a part, and what a part lies by must come before it. */
    private static DataResult<Parts> fits(Parts file) {
        java.util.Set<String> before = new java.util.HashSet<>();
        for (Map.Entry<String, Part> entry : file.parts.entrySet()) {
            Part part = entry.getValue();
            String wrong = null;
            for (Optional<String> name : List.of(part.place.of(), part.place.from(), part.like)) {
                if (name.isPresent() && !before.contains(name.get())) {
                    wrong = "there is no part " + name.get() + " above it";
                }
            }
            if (part.place.onWall() && file.wall.isEmpty()) {
                wrong = "it stands in the wall, and there is none";
            }
            if (wrong != null) {
                String why = "parts." + entry.getKey() + ": " + wrong;
                return DataResult.error(() -> why);
            }
            before.add(entry.getKey());
        }
        List<String> named = new java.util.ArrayList<>(List.of(file.entrance, file.goal));
        file.joins.forEach(join -> named.addAll(List.of(join.from, join.to)));
        for (String name : named) {
            if (!before.contains(name)) {
                return DataResult.error(() -> "there is no part " + name);
            }
        }
        if (file.yard.ground == Ground.SLOPE && file.wall.flatMap(Wall::walk).isPresent()) {
            return DataResult.error(() -> "wall.walk: only over a level yard");
        }
        return DataResult.success(file);
    }

    private static <E extends Enum<E>> Codec<E> word(Class<E> type, String what) {
        List<String> names =
                java.util.Arrays.stream(type.getEnumConstants())
                        .map(value -> value.name().toLowerCase(Locale.ROOT))
                        .toList();
        return Codec.STRING
                .validate(name -> Checks.oneOf(name, names, what))
                .xmap(
                        name -> Enum.valueOf(type, name.toUpperCase(Locale.ROOT)),
                        value -> value.name().toLowerCase(Locale.ROOT));
    }
}
