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
 * @param wildMinimumPercent minimum among all suitable wild mobs, as far as tiers allow
 * @param placePercent share of suitable mobs without a tier in a place such as an outpost
 * @param patrolPercent the same in a patrol
 * @param raidPercent the same in a raid
 * @param sewnFacePercent how many illagers with an occupation have the rare body
 * @param gear what they carry
 */
public record OccupationConfig(
        boolean enabled,
        double alonePercent,
        double wildMinimumPercent,
        double placePercent,
        double patrolPercent,
        double raidPercent,
        double sewnFacePercent,
        GearRules gear) {
    public static final OccupationConfig DEFAULT =
            new OccupationConfig(true, 2, 1.4, 40, 35, 25, 4, GearRules.DEFAULT);

    public static final Codec<OccupationConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("enabled", Codec.BOOL, DEFAULT.enabled)
                                            .forGetter(OccupationConfig::enabled),
                                    percent("alone_percent", DEFAULT.alonePercent)
                                            .forGetter(OccupationConfig::alonePercent),
                                    percent("wild_minimum_percent", DEFAULT.wildMinimumPercent)
                                            .forGetter(OccupationConfig::wildMinimumPercent),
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
