package io.github.virtuouz.slop.biomes.data;

import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Something that grows or stands in a land: a tree, a rock, a pool, a patch of plants or a small
 * piece built by hand. It has one body, and what goes on it is mixed freely. Every field has a
 * default, so that files can carry a single part, such as a crown, for others to build on.
 *
 * @param crown leaves and branches. Without a trunk it is a cushion on the ground.
 * @param hanging what hangs down from it
 * @param cover what lies on it
 * @param ring the ground around it
 */
public record Thing(
        Optional<Trunk> trunk,
        Optional<Crown> crown,
        Optional<Roots> roots,
        Optional<Hanging> hanging,
        Optional<Cover> cover,
        Optional<Ring> ring,
        Optional<Rock> rock,
        Optional<Pool> pool,
        Optional<Patch> patch,
        Optional<Piece> piece,
        Optional<Attachment> sides,
        Optional<Attachment> underside) {
    /** How far a thing may reach from its middle, to each side: two chunks. */
    public static final int FARTHEST = 32;

    /** How far it may reach if the chunk it stands in is to write all of it. */
    public static final int NEAR = 16;

    public enum TrunkShape {
        STRAIGHT,
        CROOKED,
        FALLEN,
        STUMP
    }

    public enum CrownShape {
        ROUND,
        FLAT,
        RAGGED,
        BARE,
        /** Four wings like a butterfly's, each with an eye. */
        WINGS
    }

    public enum RootShape {
        FLARE,
        STILTS,
        /** Up to a knee and down again, like the legs of an insect. */
        LEGS
    }

    public enum RockShape {
        BOULDER,
        RIDGE,
        SPIKE,
        ARCH,
        FAN
    }

    /** Where something hangs. */
    public enum From {
        /** Also under wings. */
        CROWN,
        WOOD,
        ROCK
    }

    /** From one number to another. In files also a single number. */
    public record Span(double min, double max) {
        static Codec<Span> codec(double least, double most) {
            Codec<Double> number = number(least, most);
            Codec<Span> both =
                    Fields.strict(
                            RecordCodecBuilder.<Span>mapCodec(instance ->
                                    instance.group(
                                                    number.fieldOf("min").forGetter(Span::min),
                                                    number.fieldOf("max").forGetter(Span::max))
                                            .apply(instance, Span::new)));
            return either(number.xmap(n -> new Span(n, n), Span::min), both)
                    .validate(span ->
                            span.min <= span.max
                                    ? DataResult.success(span)
                                    : DataResult.error(() -> "min is larger than max"));
        }
    }

    /** Blocks with how often each is taken. In files also a single block. */
    public record Mix(Map<String, Double> blocks) {
        static final Codec<Mix> CODEC =
                either(
                                Codec.STRING.xmap(
                                        Mix::of, mix -> mix.blocks.keySet().iterator().next()),
                                Codec.unboundedMap(Codec.STRING, number(0, 1000))
                                        .xmap(Mix::new, Mix::blocks))
                        .validate(mix ->
                                mix.blocks.values().stream().anyMatch(share -> share > 0)
                                        ? DataResult.success(mix)
                                        : DataResult.error(() -> "there is no block in it"));

        public static Mix of(String block) {
            return new Mix(Map.of(block, 1.0));
        }
    }

    /**
     * @param height of a fallen one: its length
     * @param width across, in blocks
     * @param lean how crooked it is, or how far to the side it goes
     * @param taper how much thinner it is at the top
     * @param hollow with a way in, if it is wide enough for one
     */
    public record Trunk(
            TrunkShape shape,
            Mix block,
            Span height,
            Span width,
            double lean,
            double taper,
            boolean hollow) {
        static final Codec<Trunk> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                shaped(TrunkShape.values(), TrunkShape.STRAIGHT)
                                                        .forGetter(Trunk::shape),
                                                mix("block", "minecraft:oak_log")
                                                        .forGetter(Trunk::block),
                                                span("height", 1, 48, 6, 9)
                                                        .forGetter(Trunk::height),
                                                span("width", 1, 13, 1, 1).forGetter(Trunk::width),
                                                part("lean", 0.3).forGetter(Trunk::lean),
                                                part("taper", 0.35).forGetter(Trunk::taper),
                                                Fields.optional(Codec.BOOL, "hollow", false)
                                                        .forGetter(Trunk::hollow))
                                        .apply(instance, Trunk::new)));

        /** How far to the side it goes for each block that it is high. */
        public double sideways() {
            return shape == TrunkShape.CROOKED ? lean * 0.5 : lean * 0.25;
        }

        /** From its middle to its bark, at most. */
        double half() {
            return width.max / 2 * 1.35;
        }

        /** How far it and its roots reach on the ground. */
        public double footing(Optional<Roots> roots) {
            return shape == TrunkShape.FALLEN
                    ? height.max / 2 + half() + 2
                    : half() + 1 + roots.map(r -> r.length.max + 1.5).orElse(0.0);
        }
    }

    /**
     * @param rim outside of the border
     * @param pupil the rings around and in an eye
     * @param band across the body, which is of the trunk's block
     * @param tip of the feelers
     * @param dull in blind eyes, instead of iris and glow
     * @param lift how steeply they rise: blocks up for each block out
     * @param shut how many of the eyes are half shut
     * @param blind how many of them are
     */
    public record Wings(
            Mix vein,
            Mix border,
            Mix rim,
            Mix pupil,
            Mix iris,
            Mix glow,
            Mix band,
            Mix tip,
            Mix dull,
            Span lift,
            double shut,
            double blind) {
        private static final MapCodec<Wings> FIELDS =
                RecordCodecBuilder.mapCodec(instance ->
                        instance.group(
                                        mix("vein", "minecraft:purple_terracotta")
                                                .forGetter(Wings::vein),
                                        mix("border", "minecraft:magenta_concrete")
                                                .forGetter(Wings::border),
                                        mix("rim", "minecraft:purple_concrete")
                                                .forGetter(Wings::rim),
                                        mix("pupil", "minecraft:black_concrete")
                                                .forGetter(Wings::pupil),
                                        mix("iris", "minecraft:lime_concrete")
                                                .forGetter(Wings::iris),
                                        mix("glow", "minecraft:verdant_froglight")
                                                .forGetter(Wings::glow),
                                        mix("band", "minecraft:purple_terracotta")
                                                .forGetter(Wings::band),
                                        mix("tip", "minecraft:magenta_concrete")
                                                .forGetter(Wings::tip),
                                        mix("dull", "minecraft:white_terracotta")
                                                .forGetter(Wings::dull),
                                        span("lift", 0, 1.5, 0.3, 1.3).forGetter(Wings::lift),
                                        part("shut", 0).forGetter(Wings::shut),
                                        part("blind", 0).forGetter(Wings::blind))
                                .apply(instance, Wings::new));
        static final Codec<Wings> CODEC = Fields.strict(FIELDS);
        static final Wings USUAL = CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();
    }

    /**
     * @param size from its middle to its edge
     * @param full how closed it is. The rest are gaps.
     * @param from how far up the trunk it begins
     * @param layers limit on the thickness of a cushion that follows the slope
     * @param wings only for that shape. Then {@code block} is the skin of the wings and {@code
     *     size} the length of the longer ones. Without a trunk one of them lies on the ground.
     */
    public record Crown(
            CrownShape shape,
            Mix block,
            Span size,
            double full,
            double from,
            Optional<Integer> layers,
            Wings wings) {
        static final Codec<Crown> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                shaped(CrownShape.values(), CrownShape.ROUND)
                                                        .forGetter(Crown::shape),
                                                mix("block", "minecraft:oak_leaves")
                                                        .forGetter(Crown::block),
                                                span("size", 1, 24, 3, 4).forGetter(Crown::size),
                                                part("full", 0.8).forGetter(Crown::full),
                                                part("from", 0.5).forGetter(Crown::from),
                                                Fields.optional(Codec.intRange(1, 16), "layers")
                                                        .forGetter(Crown::layers),
                                                Fields.optional(Wings.CODEC, "wings", Wings.USUAL)
                                                        .forGetter(Crown::wings))
                                        .apply(instance, Crown::new)));

        /** How far it goes from the trunk's top, at most. */
        double reach() {
            // The rear wings are shorter, so only the bent rim comes on top.
            return shape == CrownShape.WINGS ? size.max * 1.08 + 2 : size.max * 1.15 + 1;
        }
    }

    /**
     * @param block the trunk's if missing
     */
    public record Roots(RootShape shape, Optional<Mix> block, Span length, Span count) {
        static final Codec<Roots> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                shaped(RootShape.values(), RootShape.FLARE)
                                                        .forGetter(Roots::shape),
                                                Fields.optional(Mix.CODEC, "block")
                                                        .forGetter(Roots::block),
                                                span("length", 1, 14, 2, 4)
                                                        .forGetter(Roots::length),
                                                span("count", 1, 10, 3, 5).forGetter(Roots::count))
                                        .apply(instance, Roots::new)));
    }

    /**
     * @param band every third layer of its silk
     * @param inside of one that something has left
     * @param open how many of them are
     */
    public record Cocoon(Mix block, Mix band, Mix inside, Span length, double open) {
        static final Codec<Cocoon> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                mix("block", "minecraft:bone_block")
                                                        .forGetter(Cocoon::block),
                                                mix("band", "minecraft:white_terracotta")
                                                        .forGetter(Cocoon::band),
                                                mix("inside", "minecraft:black_concrete")
                                                        .forGetter(Cocoon::inside),
                                                span("length", 2, 8, 3, 5)
                                                        .forGetter(Cocoon::length),
                                                part("open", 0.35).forGetter(Cocoon::open))
                                        .apply(instance, Cocoon::new)));
    }

    /**
     * Other ground around a thing.
     *
     * @param size from its middle to its edge
     * @param edge the outermost two blocks, thinned out
     * @param plant what grows on it
     * @param share how much of it has a plant
     */
    public record Ring(
            Mix block, Optional<Mix> edge, Span size, Optional<Mix> plant, double share) {
        static final Codec<Ring> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                mix("block", "minecraft:podzol")
                                                        .forGetter(Ring::block),
                                                Fields.optional(Mix.CODEC, "edge")
                                                        .forGetter(Ring::edge),
                                                span("size", 1, 16, 3, 5).forGetter(Ring::size),
                                                Fields.optional(Mix.CODEC, "plant")
                                                        .forGetter(Ring::plant),
                                                part("share", 0.1).forGetter(Ring::share))
                                        .apply(instance, Ring::new)));
    }

    /**
     * @param tip the lowest block, if it is another one, such as a lantern
     * @param share of the places where something could hang
     * @param cocoon at its end
     */
    public record Hanging(
            Mix block,
            Optional<Mix> tip,
            Span length,
            double share,
            From from,
            Optional<Cocoon> cocoon) {
        static final Codec<Hanging> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                mix("block", "minecraft:vine")
                                                        .forGetter(Hanging::block),
                                                Fields.optional(Mix.CODEC, "tip")
                                                        .forGetter(Hanging::tip),
                                                span("length", 1, 24, 2, 6)
                                                        .forGetter(Hanging::length),
                                                part("share", 0.15).forGetter(Hanging::share),
                                                Fields.optional(
                                                                Fields.oneOf(From.values()),
                                                                "from",
                                                                From.CROWN)
                                                        .forGetter(Hanging::from),
                                                Fields.optional(Cocoon.CODEC, "cocoon")
                                                        .forGetter(Hanging::cocoon))
                                        .apply(instance, Hanging::new)));
    }

    /**
     * @param instead whether it takes the place of the uppermost blocks and doesn't lie on them
     */
    public record Cover(Mix block, double share, boolean instead) {
        static final Codec<Cover> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                mix("block", "minecraft:moss_carpet")
                                                        .forGetter(Cover::block),
                                                part("share", 0.4).forGetter(Cover::share),
                                                Fields.optional(Codec.BOOL, "instead", false)
                                                        .forGetter(Cover::instead))
                                        .apply(instance, Cover::new)));
    }

    /**
     * One ellipsoid of a ridge. Distances are fractions of its half length, half width and height.
     */
    public record Lobe(double along, double side, double radius, double width, double height) {
        static final Codec<Lobe> CODEC =
                Fields.strict(
                                RecordCodecBuilder.<Lobe>mapCodec(instance ->
                                        instance.group(
                                                        number(-1, 1)
                                                                .fieldOf("along")
                                                                .forGetter(Lobe::along),
                                                        Fields.optional(number(-2, 2), "side", 0.0)
                                                                .forGetter(Lobe::side),
                                                        number(0.05, 1)
                                                                .fieldOf("radius")
                                                                .forGetter(Lobe::radius),
                                                        Fields.optional(
                                                                        number(0.05, 1),
                                                                        "width",
                                                                        1.0)
                                                                .forGetter(Lobe::width),
                                                        Fields.optional(
                                                                        number(0.05, 1),
                                                                        "height",
                                                                        1.0)
                                                                .forGetter(Lobe::height))
                                                .apply(instance, Lobe::new)))
                        .validate(lobe ->
                                Math.abs(lobe.along) + lobe.radius <= 1
                                        ? DataResult.success(lobe)
                                        : DataResult.error(
                                                () -> "lobe reaches beyond the ends of the ridge"));
    }

    /**
     * @param size of a boulder and a spike: from the middle to the side. Of an arch and a fan: half
     *     of how wide it is.
     * @param height of all but a boulder
     * @param width how thick an arch or a fan is at its foot
     * @param sunk how much of a boulder is in the ground
     * @param gap how much of an arch is missing at the top, so that two ribs are left
     * @param count how many stand together: spikes in a group, arches behind each other
     * @param apart how far apart arches are
     * @param angle direction of a ridge, in degrees from east towards south
     * @param lobes the rounded parts of a ridge
     * @param slab half steps around the rim of a ridge
     */
    public record Rock(
            RockShape shape,
            Mix block,
            Span size,
            Span height,
            Span width,
            double sunk,
            double gap,
            Span count,
            Span apart,
            Span angle,
            List<Lobe> lobes,
            Optional<Mix> slab) {
        /** Radius of a circle around the whole ridge, including offset lobes. */
        public int radius() {
            double side =
                    lobes.stream()
                            .mapToDouble(lobe -> Math.abs(lobe.side) + lobe.width)
                            .max()
                            .orElseThrow();
            return (int) Math.ceil(Math.hypot(size.max, width.max * side / 2));
        }

        static final Codec<Rock> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                shaped(RockShape.values(), RockShape.BOULDER)
                                                        .forGetter(Rock::shape),
                                                mix("block", "minecraft:stone")
                                                        .forGetter(Rock::block),
                                                span("size", 1, 30, 2, 4).forGetter(Rock::size),
                                                span("height", 2, 48, 8, 14)
                                                        .forGetter(Rock::height),
                                                span("width", 1, 10, 2, 3).forGetter(Rock::width),
                                                part("sunk", 0.3).forGetter(Rock::sunk),
                                                part("gap", 0).forGetter(Rock::gap),
                                                span("count", 1, 9, 1, 1).forGetter(Rock::count),
                                                span("apart", 2, 12, 4, 5).forGetter(Rock::apart),
                                                span("angle", -360, 360, 0, 360)
                                                        .forGetter(Rock::angle),
                                                Fields.optional(
                                                                Lobe.CODEC.listOf(1, 12),
                                                                "lobes",
                                                                List.of(new Lobe(0, 0, 1, 1, 1)))
                                                        .forGetter(Rock::lobes),
                                                Fields.optional(Mix.CODEC, "slab")
                                                        .forGetter(Rock::slab))
                                        .apply(instance, Rock::new)));
    }

    /**
     * @param block what it is filled with
     * @param bed its floor
     * @param bank around it, if that isn't simply the land
     */
    public record Pool(String block, Span size, Span depth, Mix bed, Optional<Mix> bank) {
        static final Codec<Pool> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.optional(
                                                                Codec.STRING,
                                                                "block",
                                                                "minecraft:water")
                                                        .forGetter(Pool::block),
                                                span("size", 1, 9, 3, 6).forGetter(Pool::size),
                                                span("depth", 1, 6, 1, 2).forGetter(Pool::depth),
                                                mix("bed", "minecraft:clay").forGetter(Pool::bed),
                                                Fields.optional(Mix.CODEC, "bank")
                                                        .forGetter(Pool::bank))
                                        .apply(instance, Pool::new)));
    }

    public record Attachment(String block, double share, int group) {
        static final Codec<Attachment> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.ID
                                                        .fieldOf("block")
                                                        .forGetter(Attachment::block),
                                                part("share", 0.05).forGetter(Attachment::share),
                                                Fields.optional(Codec.intRange(1, 16), "group", 1)
                                                        .forGetter(Attachment::group))
                                        .apply(instance, Attachment::new)));
    }

    /**
     * @param share how much of it has a plant
     * @param breadth width as a fraction of length
     * @param angle direction of the long axis, in degrees from east towards south
     */
    public record Patch(
            Mix block, Optional<Mix> center, Span size, double share, double breadth, Span angle) {
        static final Codec<Patch> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                mix("block", "minecraft:short_grass")
                                                        .forGetter(Patch::block),
                                                Fields.optional(Mix.CODEC, "center")
                                                        .forGetter(Patch::center),
                                                span("size", 1, 14, 2, 5).forGetter(Patch::size),
                                                part("share", 0.5).forGetter(Patch::share),
                                                Fields.optional(number(0.05, 1), "breadth", 1.0)
                                                        .forGetter(Patch::breadth),
                                                span("angle", -360, 360, 0, 360)
                                                        .forGetter(Patch::angle))
                                        .apply(instance, Patch::new)));
    }

    /**
     * Built by hand, written as text.
     *
     * @param key what each sign stands for. A blank leaves alone what is there.
     * @param layers from the lowest up, each a list of rows
     * @param worn how much of it is missing, more at the top
     * @param follow whether each column stands on its own ground, as an old wall does
     */
    public record Piece(
            Map<String, Mix> key, List<List<String>> layers, double worn, boolean follow) {
        private static final int WIDEST = 2 * NEAR - 3;

        static final Codec<Piece> CODEC =
                Fields.strict(
                                RecordCodecBuilder.<Piece>mapCodec(instance ->
                                        instance.group(
                                                        Codec.unboundedMap(Codec.STRING, Mix.CODEC)
                                                                .fieldOf("key")
                                                                .forGetter(Piece::key),
                                                        Codec.STRING
                                                                .listOf()
                                                                .listOf()
                                                                .fieldOf("layers")
                                                                .forGetter(Piece::layers),
                                                        part("worn", 0).forGetter(Piece::worn),
                                                        Fields.optional(Codec.BOOL, "follow", false)
                                                                .forGetter(Piece::follow))
                                                .apply(instance, Piece::new)))
                        .validate(Piece::checked);

        private static DataResult<Piece> checked(Piece piece) {
            for (String sign : piece.key.keySet()) {
                if (sign.length() != 1 || sign.isBlank()) {
                    return DataResult.error(() -> "key: not a single sign: \"" + sign + "\"");
                }
            }
            for (List<String> layer : piece.layers) {
                for (String row : layer) {
                    for (char sign : row.toCharArray()) {
                        if (sign != ' ' && !piece.key.containsKey("" + sign)) {
                            return DataResult.error(
                                    () -> "layers: the key doesn't say what " + sign + " is");
                        }
                    }
                }
            }
            if (piece.across() > WIDEST) {
                return DataResult.error(() -> "layers: at most " + WIDEST + " blocks across");
            }
            return piece.layers.stream().flatMap(List::stream).allMatch(String::isBlank)
                    ? DataResult.error(() -> "layers: there is nothing in them")
                    : DataResult.success(piece);
        }

        /** The longer of its two sides. */
        public int across() {
            return layers.stream()
                    .mapToInt(layer ->
                            Math.max(
                                    layer.size(),
                                    layer.stream().mapToInt(String::length).max().orElse(0)))
                    .max()
                    .orElse(0);
        }
    }

    static final Codec<Thing> CODEC =
            Fields.strict(
                            RecordCodecBuilder.<Thing>mapCodec(instance ->
                                    instance.group(
                                                    Fields.optional(Trunk.CODEC, "trunk")
                                                            .forGetter(Thing::trunk),
                                                    Fields.optional(Crown.CODEC, "crown")
                                                            .forGetter(Thing::crown),
                                                    Fields.optional(Roots.CODEC, "roots")
                                                            .forGetter(Thing::roots),
                                                    Fields.optional(Hanging.CODEC, "hanging")
                                                            .forGetter(Thing::hanging),
                                                    Fields.optional(Cover.CODEC, "cover")
                                                            .forGetter(Thing::cover),
                                                    Fields.optional(Ring.CODEC, "ring")
                                                            .forGetter(Thing::ring),
                                                    Fields.optional(Rock.CODEC, "rock")
                                                            .forGetter(Thing::rock),
                                                    Fields.optional(Pool.CODEC, "pool")
                                                            .forGetter(Thing::pool),
                                                    Fields.optional(Patch.CODEC, "patch")
                                                            .forGetter(Thing::patch),
                                                    Fields.optional(Piece.CODEC, "piece")
                                                            .forGetter(Thing::piece),
                                                    Fields.optional(Attachment.CODEC, "sides")
                                                            .forGetter(Thing::sides),
                                                    Fields.optional(Attachment.CODEC, "underside")
                                                            .forGetter(Thing::underside))
                                            .apply(instance, Thing::new)))
                    .validate(Thing::checked);

    private static DataResult<Thing> checked(Thing thing) {
        if (thing.bodies() > 1) {
            return DataResult.error(
                    () -> "a thing is one of these: trunk with crown, rock, pool, patch, piece");
        }
        int reach = thing.reach();
        return reach <= FARTHEST
                ? DataResult.success(thing)
                : DataResult.error(() ->
                        "reaches up to "
                                + reach
                                + " blocks to each side, "
                                + FARTHEST
                                + " is the most. Make it lower, straighter or smaller");
    }

    private long bodies() {
        return Stream.of(
                        trunk.isPresent() || crown.isPresent(),
                        rock.isPresent(),
                        pool.isPresent(),
                        patch.isPresent(),
                        piece.isPresent())
                .filter(there -> there)
                .count();
    }

    /** Whether it is something by itself, and not only a part for others to build on. */
    public boolean stands() {
        return bodies() == 1;
    }

    /** The farthest that any of its blocks can be from its middle, to each side. */
    public int reach() {
        double far = 0;
        if (trunk.isPresent()) {
            Trunk t = trunk.get();
            double half = t.half();
            double foot = t.footing(roots);
            far =
                    switch (t.shape) {
                        case FALLEN, STUMP -> foot;
                        case STRAIGHT, CROOKED ->
                                Math.max(
                                        foot,
                                        t.height.max * t.sideways()
                                                + half
                                                + crown.map(Crown::reach).orElse(1.0));
                    };
        } else if (crown.isPresent()) {
            Crown low = crown.get();
            // A fallen wing lies around its middle.
            far = low.size.max * (low.shape == CrownShape.WINGS ? 0.68 : 1.3) + 1;
        }
        far = Math.max(far, ring.map(r -> r.size.max + 3).orElse(0.0));
        if (rock.isPresent()) {
            Rock r = rock.get();
            far =
                    switch (r.shape) {
                        case RIDGE -> r.radius();
                        case BOULDER -> r.size.max * 1.75 + 1;
                        case SPIKE ->
                                r.size.max * (r.count.max > 1 ? 3 : 1.3) + r.height.max * 0.2 + 1;
                        case ARCH ->
                                Math.max(r.size.max, (r.count.max - 1) * r.apart.max / 2)
                                        + r.width.max / 2
                                        + 2;
                        case FAN -> r.size.max + r.width.max / 2 + 1;
                    };
        }
        if (pool.isPresent()) {
            far = pool.get().size.max * 1.3 + 4;
        }
        if (patch.isPresent()) {
            far = patch.get().size.max + 1;
        }
        if (piece.isPresent()) {
            far = piece.get().across() / 2.0 + 1;
        }
        return (int) Math.ceil(far);
    }

    /** Whether the chunks around the one it stands in have to help writing it. */
    public boolean large() {
        return reach() > NEAR;
    }

    private static MapCodec<Double> part(String name, double fallback) {
        return Fields.optional(number(0, 1), name, fallback);
    }

    private static MapCodec<Mix> mix(String name, String fallback) {
        return Fields.optional(Mix.CODEC, name, Mix.of(fallback));
    }

    private static MapCodec<Span> span(
            String name, double least, double most, double min, double max) {
        return Fields.optional(Span.codec(least, most), name, new Span(min, max));
    }

    private static <E extends Enum<E>> MapCodec<E> shaped(E[] values, E fallback) {
        return Fields.optional(Fields.oneOf(values), "shape", fallback);
    }

    static Codec<Double> number(double least, double most) {
        return Codec.DOUBLE.validate(value ->
                value >= least && value <= most
                        ? DataResult.success(value)
                        : DataResult.error(() ->
                                brief(value)
                                        + " is not from "
                                        + brief(least)
                                        + " to "
                                        + brief(most)));
    }

    private static String brief(double value) {
        return value == Math.rint(value) ? "" + (long) value : "" + value;
    }

    /**
     * What is written in one of two ways. Only the mistake of the way that was taken is told: an
     * object is the full one.
     */
    static <A> Codec<A> either(Codec<A> plain, Codec<A> full) {
        return new Codec<>() {
            @Override
            public <T> DataResult<Pair<A, T>> decode(DynamicOps<T> ops, T input) {
                return (ops.getMap(input).isSuccess() ? full : plain).decode(ops, input);
            }

            @Override
            public <T> DataResult<T> encode(A value, DynamicOps<T> ops, T prefix) {
                return full.encode(value, ops, prefix);
            }
        };
    }
}
