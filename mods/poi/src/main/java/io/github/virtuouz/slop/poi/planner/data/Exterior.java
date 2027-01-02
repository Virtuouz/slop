package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The {@code outside} of a {@code style} file: how walls, roofs and windows are shaped. A style
 * without it is built as a plain shell.
 *
 * @param windows a window by room category or room id; other rooms use the style's {@code
 *     window_shapes}
 * @param features rare things that only a few places have
 * @param around what lies around a single building on the land
 * @param sod whether the land's top block covers cellars that reach out from under the house
 */
public record Exterior(
        Walls walls,
        Roof roof,
        Map<String, String> windows,
        List<Feature> features,
        boolean sod,
        Optional<Around> around) {
    public Exterior(Walls walls, Roof roof, Map<String, String> windows, List<Feature> features) {
        this(walls, roof, windows, features, false, Optional.empty());
    }

    /**
     * @param base how many courses of the {@code base} blocks are at the foot
     * @param plinth whether the foot sticks out by a step
     * @param support what stands along the walls at regular distances
     * @param spacing about how far apart the supports are
     * @param cornice what runs under the roof
     */
    public record Walls(int base, boolean plinth, String support, int spacing, String cornice) {
        static final Walls DEFAULT = new Walls(1, true, "slop_poi:buttress", 4, "slop_poi:corbels");
    }

    /**
     * @param pitch how many blocks a roof rises for each block inwards
     * @param overhang how far it reaches past the walls
     * @param tower shapes for towers, instead of {@code roof_shapes}
     */
    public record Roof(
            int pitch,
            int overhang,
            List<Weighted> tower,
            boolean turrets,
            boolean crest,
            boolean belfry) {
        static final Roof DEFAULT = new Roof(1, 1, List.of(), false, false, true);
    }

    /**
     * @param chance how many places of the purposes have it, 0 to 1
     * @param purposes empty for every purpose
     */
    public record Feature(String id, double chance, List<String> purposes) {}

    private static Codec<String> oneOf(String what, String... names) {
        List<String> known = List.of(names).stream().map(name -> "slop_poi:" + name).toList();
        return Fields.ID.validate(id -> Checks.oneOf(id, known, what));
    }

    private static final Codec<Walls> WALLS =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.optional(
                                                            Codec.intRange(0, 3),
                                                            "base",
                                                            Walls.DEFAULT.base())
                                                    .forGetter(Walls::base),
                                            Fields.optional(Codec.BOOL, "plinth", true)
                                                    .forGetter(Walls::plinth),
                                            Fields.optional(
                                                            oneOf(
                                                                    "support",
                                                                    "buttress",
                                                                    "pilaster",
                                                                    "timber",
                                                                    "none"),
                                                            "support",
                                                            Walls.DEFAULT.support())
                                                    .forGetter(Walls::support),
                                            Fields.optional(
                                                            Codec.intRange(3, 8),
                                                            "spacing",
                                                            Walls.DEFAULT.spacing())
                                                    .forGetter(Walls::spacing),
                                            Fields.optional(
                                                            oneOf(
                                                                    "cornice", "corbels", "ledge",
                                                                    "none"),
                                                            "cornice",
                                                            Walls.DEFAULT.cornice())
                                                    .forGetter(Walls::cornice))
                                    .apply(instance, Walls::new)));

    private static final Codec<Roof> ROOF =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.optional(Codec.intRange(1, 3), "pitch", 1)
                                                    .forGetter(Roof::pitch),
                                            Fields.optional(Codec.intRange(0, 2), "overhang", 1)
                                                    .forGetter(Roof::overhang),
                                            Fields.optional(
                                                            Weighted.CODEC.listOf(),
                                                            "tower",
                                                            List.of())
                                                    .forGetter(Roof::tower),
                                            Fields.optional(Codec.BOOL, "turrets", false)
                                                    .forGetter(Roof::turrets),
                                            Fields.optional(Codec.BOOL, "crest", false)
                                                    .forGetter(Roof::crest),
                                            Fields.optional(Codec.BOOL, "belfry", true)
                                                    .forGetter(Roof::belfry))
                                    .apply(instance, Roof::new)));

    private static final Codec<Feature> FEATURE =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.required(
                                                            oneOf(
                                                                    "feature",
                                                                    "leaning_spire",
                                                                    "broken_bridge",
                                                                    "gibbet"),
                                                            "id")
                                                    .forGetter(Feature::id),
                                            Fields.optional(Codec.doubleRange(0, 1), "chance", 0.1)
                                                    .forGetter(Feature::chance),
                                            Fields.optional(
                                                            Fields.ID.listOf(),
                                                            "purposes",
                                                            List.of())
                                                    .forGetter(Feature::purposes))
                                    .apply(instance, Feature::new)));

    static final Codec<Exterior> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.optional(WALLS, "walls", Walls.DEFAULT)
                                                    .forGetter(Exterior::walls),
                                            Fields.optional(ROOF, "roof", Roof.DEFAULT)
                                                    .forGetter(Exterior::roof),
                                            Fields.optional(
                                                            Codec.unboundedMap(
                                                                    Codec.STRING,
                                                                    oneOf(
                                                                            "window", "slit",
                                                                            "lancet", "shutter",
                                                                            "grate", "none")),
                                                            "windows",
                                                            Map.of())
                                                    .forGetter(Exterior::windows),
                                            Fields.optional(FEATURE.listOf(), "features", List.of())
                                                    .forGetter(Exterior::features),
                                            Fields.optional(Codec.BOOL, "sod", false)
                                                    .forGetter(Exterior::sod),
                                            Around.CODEC
                                                    .optionalFieldOf("around")
                                                    .forGetter(Exterior::around))
                                    .apply(instance, Exterior::new)));
}
