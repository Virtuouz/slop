package io.github.virtuouz.slop.occupations.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * {@code config/slop_occupations.json}. The occupations themselves are data files, see {@link
 * OccupationFiles}.
 *
 * @param enabled off, nobody gets an occupation, and those who have one don't act on it
 * @param alonePercent share of suitable wild mobs without a tier
 * @param matchTiers match the occupation share to the tier share when both mods are present
 * @param placePercent share of suitable mobs without a tier in a place such as an outpost
 * @param patrolPercent the same in a patrol
 * @param raidPercent the same in a raid
 * @param sewnFacePercent how many illagers with an occupation have the rare body
 * @param gear what they carry
 */
public record OccupationConfig(
        boolean enabled,
        double alonePercent,
        boolean matchTiers,
        double placePercent,
        double patrolPercent,
        double raidPercent,
        double sewnFacePercent,
        GearRules gear) {
    public static final OccupationConfig DEFAULT =
            new OccupationConfig(true, 2, true, 40, 35, 25, 4, GearRules.DEFAULT);

    public static final Codec<OccupationConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("enabled", Codec.BOOL, DEFAULT.enabled)
                                            .forGetter(OccupationConfig::enabled),
                                    percent("alone_percent", DEFAULT.alonePercent)
                                            .forGetter(OccupationConfig::alonePercent),
                                    Settings.setting("match_tiers", Codec.BOOL, DEFAULT.matchTiers)
                                            .forGetter(OccupationConfig::matchTiers),
                                    percent("place_percent", DEFAULT.placePercent)
                                            .forGetter(OccupationConfig::placePercent),
                                    percent("patrol_percent", DEFAULT.patrolPercent)
                                            .forGetter(OccupationConfig::patrolPercent),
                                    percent("raid_percent", DEFAULT.raidPercent)
                                            .forGetter(OccupationConfig::raidPercent),
                                    percent("sewn_face_percent", DEFAULT.sewnFacePercent)
                                            .forGetter(OccupationConfig::sewnFacePercent),
                                    Settings.setting("gear", GearRules.CODEC, DEFAULT.gear)
                                            .forGetter(OccupationConfig::gear))
                            .apply(i, OccupationConfig::new));

    private static MapCodec<Double> percent(String name, double usual) {
        return Settings.setting(name, Codec.doubleRange(0, 100), usual);
    }
}
