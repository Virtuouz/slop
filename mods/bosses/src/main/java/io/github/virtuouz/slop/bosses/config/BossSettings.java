package io.github.virtuouz.slop.bosses.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.List;

/**
 * One boss's numbers. Distances are in blocks.
 *
 * @param health for one player. The game allows 1024, so above that each point counts for more
 * @param scale of its size: the model, the hitboxes and the reach of its parts
 * @param phaseHealth a new phase starts when its health falls to each of these shares
 * @param weakSeconds how long a weak state lasts
 * @param weakMinGapSeconds no weak state from stagger sooner than this after the last one
 * @param staggerBar points to fill its stagger bar, with Slop Combat, or 0 for none
 * @param weaponMinTier a weapon of these tiers is asked for, with Slop Weapons; 0 for none
 * @param barRange how near a player sees its boss bar without being in the fight
 * @param aggroRange how near a player is noticed
 * @param calmRange how far from it a player still counts as in the fight
 * @param deathSeconds how long its body stays to show its death
 */
public record BossSettings(
        double health,
        double armor,
        double scale,
        double arrivalSeconds,
        List<Double> phaseHealth,
        double weakSeconds,
        double weakDamageMultiplier,
        double weakMinGapSeconds,
        double staggerBar,
        int xp,
        int weaponMinTier,
        int weaponMaxTier,
        double barRange,
        double aggroRange,
        double calmRange,
        double deathSeconds) {

    /** The settings of one boss, where whatever a file leaves out is the given default. */
    static Codec<BossSettings> codec(BossSettings d) {
        Codec<Double> share = BossConfig.number(0.01, 0.99);
        return RecordCodecBuilder.create(i ->
                i.group(
                                Settings.setting(
                                                "health", BossConfig.number(1, 1_000_000), d.health)
                                        .forGetter(BossSettings::health),
                                Settings.setting("armor", BossConfig.number(0, 30), d.armor)
                                        .forGetter(BossSettings::armor),
                                Settings.setting("scale", BossConfig.number(0.1, 4), d.scale)
                                        .forGetter(BossSettings::scale),
                                Settings.setting(
                                                "arrival_seconds",
                                                BossConfig.number(0, 60),
                                                d.arrivalSeconds)
                                        .forGetter(BossSettings::arrivalSeconds),
                                Settings.setting("phase_health", share.listOf(), d.phaseHealth)
                                        .forGetter(BossSettings::phaseHealth),
                                Settings.setting(
                                                "weak_seconds",
                                                BossConfig.number(0, 600),
                                                d.weakSeconds)
                                        .forGetter(BossSettings::weakSeconds),
                                Settings.setting(
                                                "weak_damage_multiplier",
                                                BossConfig.number(0, 100),
                                                d.weakDamageMultiplier)
                                        .forGetter(BossSettings::weakDamageMultiplier),
                                Settings.setting(
                                                "weak_min_gap_seconds",
                                                BossConfig.number(0, 600),
                                                d.weakMinGapSeconds)
                                        .forGetter(BossSettings::weakMinGapSeconds),
                                Settings.setting(
                                                "stagger_bar",
                                                BossConfig.number(0, 1_000_000),
                                                d.staggerBar)
                                        .forGetter(BossSettings::staggerBar),
                                Settings.setting("xp", Codec.intRange(0, 100_000), d.xp)
                                        .forGetter(BossSettings::xp),
                                Settings.setting(
                                                "weapon_min_tier",
                                                Codec.intRange(0, 5),
                                                d.weaponMinTier)
                                        .forGetter(BossSettings::weaponMinTier),
                                Settings.setting(
                                                "weapon_max_tier",
                                                Codec.intRange(0, 5),
                                                d.weaponMaxTier)
                                        .forGetter(BossSettings::weaponMaxTier),
                                Settings.setting("bar_range", BossConfig.number(0, 512), d.barRange)
                                        .forGetter(BossSettings::barRange),
                                Settings.setting(
                                                "aggro_range",
                                                BossConfig.number(0, 128),
                                                d.aggroRange)
                                        .forGetter(BossSettings::aggroRange),
                                Settings.setting(
                                                "calm_range",
                                                BossConfig.number(1, 512),
                                                d.calmRange)
                                        .forGetter(BossSettings::calmRange),
                                // One object takes at most 16 fields, and these are all of them.
                                Settings.setting(
                                                "death_seconds",
                                                BossConfig.number(0, 60),
                                                d.deathSeconds)
                                        .forGetter(BossSettings::deathSeconds))
                        .apply(i, BossSettings::new));
    }
}
