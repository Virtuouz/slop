package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;

/**
 * A {@code poi} file: what a place is for, how it may look and where it may stand.
 *
 * @param site where it may stand
 * @param rarity 1 is common; a place with 4 is chosen a quarter as often
 * @param floors how far it goes up and down from the entrance
 * @param maxMobs the most mobs that are placed in it
 * @param parts the {@code parts} file of a place made of several buildings
 * @param key what opens its locked doors and vaults
 * @param storey blocks from every floor to the next, so that a room can be several floors high; 0
 *     to make each floor as high as its rooms
 * @param snug whether rooms grow into the space of the house that no room has
 * @param galleries whether corridors below the ground are three blocks wide and lit where there is
 *     space for it
 * @param wayOut whether a ladder leads from a room near the goal of a place below the ground up to
 *     the land, under a hatch that only opens from below
 */
public record Poi(
        String purpose,
        List<Weighted> styles,
        List<Weighted> histories,
        SiteRules site,
        Size size,
        int rarity,
        Floors floors,
        int maxMobs,
        Optional<String> parts,
        boolean snug,
        Optional<Lock> key,
        int storey,
        boolean galleries,
        boolean wayOut) {
    /** The kinds of site the mod has. Other mods can register more. */
    public static final List<String> SITE_KINDS =
            List.of(
                    "slop_poi:surface",
                    "slop_poi:underground",
                    "slop_poi:below_ceiling",
                    "slop_poi:floating_island");

    private static final Codec<Integer> STOREY =
            Codec.intRange(0, 12)
                    .validate(storey ->
                            storey == 0 || storey > 3
                                    ? DataResult.success(storey)
                                    : DataResult.error(() -> "a storey is 4 to 12 blocks"));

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

    public Poi(
            String purpose,
            List<Weighted> styles,
            List<Weighted> histories,
            SiteRules site,
            Size size,
            int rarity,
            Floors floors,
            int maxMobs) {
        this(
                purpose,
                styles,
                histories,
                site,
                size,
                rarity,
                floors,
                maxMobs,
                Optional.empty(),
                false,
                Optional.empty(),
                0,
                false,
                false);
    }

    /** The same place with only these styles and histories to choose from. */
    public Poi choosing(List<Weighted> ofStyle, List<Weighted> ofHistory) {
        return new Poi(
                purpose, ofStyle, ofHistory, site, size, rarity, floors, maxMobs, parts, snug, key,
                storey, galleries, wayOut);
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
                                                    .forGetter(Poi::maxMobs),
                                            Fields.ID
                                                    .optionalFieldOf("parts")
                                                    .forGetter(Poi::parts),
                                            Fields.optional(Codec.BOOL, "snug", false)
                                                    .forGetter(Poi::snug),
                                            Fields.named(Lock.CODEC, "key")
                                                    .optionalFieldOf("key")
                                                    .forGetter(Poi::key),
                                            Fields.optional(STOREY, "storey", 0)
                                                    .forGetter(Poi::storey),
                                            Fields.optional(Codec.BOOL, "galleries", false)
                                                    .forGetter(Poi::galleries),
                                            Fields.optional(Codec.BOOL, "way_out", false)
                                                    .forGetter(Poi::wayOut))
                                    .apply(instance, Poi::new)));
}
