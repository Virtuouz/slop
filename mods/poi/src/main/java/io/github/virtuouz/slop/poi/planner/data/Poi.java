package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

/**
 * A {@code poi} file: what a place is for, how it may look and where it may stand.
 *
 * @param site where it may stand
 * @param rarity 1 is common; a place with 4 is chosen a quarter as often
 * @param floors how far it goes up and down from the entrance
 * @param maxMobs the most mobs that are placed in it
 */
public record Poi(
        String purpose,
        List<Weighted> styles,
        List<Weighted> histories,
        SiteRules site,
        Size size,
        int rarity,
        Floors floors,
        int maxMobs) {
    /** The kinds of site the mod has. Other mods can register more. */
    public static final List<String> SITE_KINDS =
            List.of(
                    "slop_poi:surface",
                    "slop_poi:underground",
                    "slop_poi:below_ceiling",
                    "slop_poi:floating_island");

    /** How many mobs a place has at most, if its file doesn't say. */
    public static final int USUAL_MOBS = 12;

    public Poi(
            String purpose,
            List<Weighted> styles,
            List<Weighted> histories,
            SiteRules site,
            Size size,
            int rarity,
            Floors floors) {
        this(purpose, styles, histories, site, size, rarity, floors, USUAL_MOBS);
    }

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
                                            Fields.required(SiteRules.CODEC, "site")
                                                    .forGetter(Poi::site),
                                            Fields.required(Size.CODEC, "size")
                                                    .forGetter(Poi::size),
                                            Fields.optional(
                                                            Codec.intRange(1, 1_000_000),
                                                            "rarity",
                                                            1)
                                                    .forGetter(Poi::rarity),
                                            Fields.optional(Floors.CODEC, "floors", Floors.DEFAULT)
                                                    .forGetter(Poi::floors),
                                            Fields.optional(
                                                            Codec.intRange(0, 200),
                                                            "max_mobs",
                                                            USUAL_MOBS)
                                                    .forGetter(Poi::maxMobs))
                                    .apply(instance, Poi::new)));
}
