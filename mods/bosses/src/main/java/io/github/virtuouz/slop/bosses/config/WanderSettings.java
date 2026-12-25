package io.github.virtuouz.slop.bosses.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * How Bula comes into the Overworld by himself.
 *
 * @param hoursBetween for each hour somebody plays there, the chance is one in so many; 0 for never
 * @param nearest how far from a player he appears, in blocks
 * @param daysHeStays in days of the game, before he wanders off if nobody fights him
 */
public record WanderSettings(double hoursBetween, double nearest, double daysHeStays) {
    public static final WanderSettings DEFAULT = new WanderSettings(25, 72, 1);

    static final Codec<WanderSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    number("hours_between", 0, 100_000, DEFAULT.hoursBetween)
                                            .forGetter(WanderSettings::hoursBetween),
                                    number("nearest", 32, 128, DEFAULT.nearest)
                                            .forGetter(WanderSettings::nearest),
                                    number("days_he_stays", 0.1, 1000, DEFAULT.daysHeStays)
                                            .forGetter(WanderSettings::daysHeStays))
                            .apply(i, WanderSettings::new));

    private static MapCodec<Double> number(String name, double min, double max, double usual) {
        return Settings.setting(name, Codec.doubleRange(min, max), usual);
    }
}
