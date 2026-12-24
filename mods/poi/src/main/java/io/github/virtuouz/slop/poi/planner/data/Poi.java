package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * A {@code poi} file: what a place is for, how it may look and where it may stand.
 *
 * @param site the kind of site, one of {@link #SITE_KINDS}
 * @param rarity 1 is common; a place with 4 is chosen a quarter as often
 */
public record Poi(
        String purpose,
        List<Weighted> styles,
        List<Weighted> histories,
        String site,
        Size size,
        int rarity) {
    public static final List<String> SITE_KINDS =
            List.of("slop_poi:surface", "slop_poi:underground", "slop_poi:nether", "slop_poi:end");

    private static final Codec<String> SITE =
            Fields.strict(
                    Fields.required(
                            Fields.ID.validate(
                                    kind -> Checks.oneOf(kind, SITE_KINDS, "kind of site")),
                            "kind"));

    public static final Codec<Poi> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.required(Fields.ID, "purpose")
                                                    .forGetter(Poi::purpose),
                                            Fields.required(Checks.choices(), "styles")
                                                    .forGetter(Poi::styles),
                                            Fields.required(Checks.choices(), "histories")
                                                    .forGetter(Poi::histories),
                                            Fields.required(SITE, "site").forGetter(Poi::site),
                                            Fields.required(Size.CODEC, "size")
                                                    .forGetter(Poi::size),
                                            Fields.optional(
                                                            Codec.intRange(1, 1_000_000),
                                                            "rarity",
                                                            1)
                                                    .forGetter(Poi::rarity))
                                    .apply(instance, Poi::new)));
}
