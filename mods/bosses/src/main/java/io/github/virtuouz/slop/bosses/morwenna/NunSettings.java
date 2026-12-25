package io.github.virtuouz.slop.bosses.morwenna;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * The spells of her three nuns, and when she raises them. Their health and their turns are under
 * {@code followers}. Distances are in blocks.
 *
 * @param spellRange a nun casts at players this near
 * @param emberDamage what the ball of fire does
 * @param emberSpeed how far it flies each second
 * @param emberFireSeconds how long it sets on fire
 * @param chainRadius the circle the drowned hands reach out of
 * @param chainWarnSeconds how long it shows before they do
 * @param chainSlowSeconds how long they slow whoever stood in it
 * @param chainRestSeconds after being slowed, a player can't be slowed again for this long
 * @param veilShare the share of the damage that the thread takes away
 * @param veilSeconds how long a thread lasts
 * @param veilRestSeconds no new thread this long after the last one ended
 * @param reviveDelaySeconds how long a nun lies before she starts to raise her
 */
public record NunSettings(
        double spellRange,
        double emberDamage,
        double emberSpeed,
        double emberFireSeconds,
        double chainRadius,
        double chainWarnSeconds,
        double chainSlowSeconds,
        double chainRestSeconds,
        double veilShare,
        double veilSeconds,
        double veilRestSeconds,
        double reviveDelaySeconds) {

    public static final NunSettings DEFAULT =
            new NunSettings(20, 5, 8, 3, 2, 1.2, 2, 5, 0.5, 10, 8, 10);

    static final Codec<NunSettings> CODEC = codec(DEFAULT);

    private static Codec<NunSettings> codec(NunSettings d) {
        Codec<Double> seconds = Codec.doubleRange(0, 600);
        Codec<Double> distance = Codec.doubleRange(0, 64);
        return RecordCodecBuilder.create(i ->
                i.group(
                                Settings.setting("spell_range", distance, d.spellRange)
                                        .forGetter(NunSettings::spellRange),
                                Settings.setting(
                                                "ember_damage",
                                                Codec.doubleRange(0, 1000),
                                                d.emberDamage)
                                        .forGetter(NunSettings::emberDamage),
                                Settings.setting(
                                                "ember_speed",
                                                Codec.doubleRange(1, 40),
                                                d.emberSpeed)
                                        .forGetter(NunSettings::emberSpeed),
                                Settings.setting("ember_fire_seconds", seconds, d.emberFireSeconds)
                                        .forGetter(NunSettings::emberFireSeconds),
                                Settings.setting("chain_radius", distance, d.chainRadius)
                                        .forGetter(NunSettings::chainRadius),
                                Settings.setting("chain_warn_seconds", seconds, d.chainWarnSeconds)
                                        .forGetter(NunSettings::chainWarnSeconds),
                                Settings.setting("chain_slow_seconds", seconds, d.chainSlowSeconds)
                                        .forGetter(NunSettings::chainSlowSeconds),
                                Settings.setting("chain_rest_seconds", seconds, d.chainRestSeconds)
                                        .forGetter(NunSettings::chainRestSeconds),
                                Settings.setting(
                                                "veil_share",
                                                Codec.doubleRange(0, 0.95),
                                                d.veilShare)
                                        .forGetter(NunSettings::veilShare),
                                Settings.setting("veil_seconds", seconds, d.veilSeconds)
                                        .forGetter(NunSettings::veilSeconds),
                                Settings.setting("veil_rest_seconds", seconds, d.veilRestSeconds)
                                        .forGetter(NunSettings::veilRestSeconds),
                                Settings.setting(
                                                "revive_delay_seconds",
                                                seconds,
                                                d.reviveDelaySeconds)
                                        .forGetter(NunSettings::reviveDelaySeconds))
                        .apply(i, NunSettings::new));
    }
}
