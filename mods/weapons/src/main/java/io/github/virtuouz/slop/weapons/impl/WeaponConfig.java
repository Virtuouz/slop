package io.github.virtuouz.slop.weapons.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.api.score.ScoreSettings;

/** {@code config/slop_weapons.json}. */
public record WeaponConfig(
        double powerScale, double maxShare, int rerollMaterials, int rerollLevels) {
    private static final int REROLL_MATERIALS = 8;
    private static final int REROLL_LEVELS = 10;

    public static final WeaponConfig DEFAULT =
            new WeaponConfig(ScoreSettings.DEFAULT.powerScale(), ScoreSettings.DEFAULT.maxShare());

    /** With the usual price for a re-roll. */
    public WeaponConfig(double powerScale, double maxShare) {
        this(powerScale, maxShare, REROLL_MATERIALS, REROLL_LEVELS);
    }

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
                                            .forGetter(WeaponConfig::maxShare),
                                    Settings.setting(
                                                    "reroll_materials",
                                                    Codec.intRange(1, 64),
                                                    REROLL_MATERIALS)
                                            .forGetter(WeaponConfig::rerollMaterials),
                                    // Above 38 the anvil's screen would say "Too Expensive".
                                    Settings.setting(
                                                    "reroll_levels",
                                                    Codec.intRange(0, 38),
                                                    REROLL_LEVELS)
                                            .forGetter(WeaponConfig::rerollLevels))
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
