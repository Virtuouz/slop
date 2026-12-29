package io.github.virtuouz.slop.graves.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * {@code config/slop_graves.json}.
 *
 * @param enabled whether deaths make graves. Those that stand already stay
 * @param minutes of the owner's played time that a new grave stands
 * @param openToAll whether everybody can open every grave
 * @param saveMark how much a grave has to be worth to be saved when its time is up: 1 is as good as
 *     crafted diamond gear. See {@link Judges}
 * @param merchant who sells saved graves back
 */
public record GravesConfig(
        boolean enabled,
        double minutes,
        boolean openToAll,
        double saveMark,
        MerchantRules merchant) {
    public static final GravesConfig DEFAULT =
            new GravesConfig(true, 30, false, 1, MerchantRules.DEFAULT);

    public static final Codec<GravesConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("enabled", Codec.BOOL, DEFAULT.enabled)
                                            .forGetter(GravesConfig::enabled),
                                    Settings.setting(
                                                    "minutes",
                                                    Codec.doubleRange(0.1, 100_000),
                                                    DEFAULT.minutes)
                                            .forGetter(GravesConfig::minutes),
                                    Settings.setting("open_to_all", Codec.BOOL, DEFAULT.openToAll)
                                            .forGetter(GravesConfig::openToAll),
                                    Settings.setting(
                                                    "save_mark",
                                                    Codec.doubleRange(0, 1000),
                                                    DEFAULT.saveMark)
                                            .forGetter(GravesConfig::saveMark),
                                    Settings.setting(
                                                    "merchant",
                                                    MerchantRules.CODEC,
                                                    DEFAULT.merchant)
                                            .forGetter(GravesConfig::merchant))
                            .apply(i, GravesConfig::new));

    int ticks() {
        return (int) Math.round(minutes * 60 * 20);
    }
}
