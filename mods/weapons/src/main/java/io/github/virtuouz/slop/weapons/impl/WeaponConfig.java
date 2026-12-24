package io.github.virtuouz.slop.weapons.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.api.score.ScoreSettings;

/** {@code config/slop_weapons.json}. */
public record WeaponConfig(double powerScale, double maxShare) {
    public static final WeaponConfig DEFAULT =
            new WeaponConfig(ScoreSettings.DEFAULT.powerScale(), ScoreSettings.DEFAULT.maxShare());

    public static final Codec<WeaponConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "power_scale",
                                                    number("power_scale", 0.01, 100),
                                                    DEFAULT.powerScale())
                                            .forGetter(WeaponConfig::powerScale),
                                    Settings.setting(
                                                    "max_share",
                                                    number("max_share", 0, 0.9),
                                                    DEFAULT.maxShare())
                                            .forGetter(WeaponConfig::maxShare))
                            .apply(i, WeaponConfig::new));

    private static ConfigFile<WeaponConfig> file;

    public static ConfigFile<WeaponConfig> file() {
        return file;
    }

    static void register() {
        file = ConfigFile.register(SlopWeapons.MOD_ID, CODEC, DEFAULT);
    }

    private static Codec<Double> number(String name, double min, double max) {
        return Codec.DOUBLE.validate(value ->
                value >= min && value <= max
                        ? DataResult.success(value)
                        : DataResult.error(() ->
                                name
                                        + ": must be from "
                                        + min
                                        + " to "
                                        + max
                                        + ", but is "
                                        + value));
    }
}
