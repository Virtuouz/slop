package io.github.virtuouz.slop.downed.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * {@code config/slop_downed.json}.
 *
 * @param enabled without it everybody dies as in vanilla, and those who are down get up
 * @param downedHealth what somebody has who goes down, in points
 * @param bleedSeconds how long that lasts if nothing hits them
 * @param helpSeconds how long somebody has to hold the use key beside them
 * @param risenHealthPercent of their own health, which they get up with
 * @param againMinutes going down again within this time is worse
 * @param againFactor how much faster the bleeding is then, each time
 * @param crawlSpeedPercent of walking
 * @param giveUpSeconds how long the key has to be held, 0 for at once
 */
public record DownedConfig(
        boolean enabled,
        double downedHealth,
        double bleedSeconds,
        double helpSeconds,
        double risenHealthPercent,
        double againMinutes,
        double againFactor,
        double crawlSpeedPercent,
        double giveUpSeconds) {
    public static final DownedConfig DEFAULT = new DownedConfig(true, 20, 30, 4, 30, 5, 2, 20, 1);

    public static final Codec<DownedConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("enabled", Codec.BOOL, DEFAULT.enabled)
                                            .forGetter(DownedConfig::enabled),
                                    Settings.setting(
                                                    "downed_health",
                                                    Codec.doubleRange(1, 200),
                                                    DEFAULT.downedHealth)
                                            .forGetter(DownedConfig::downedHealth),
                                    Settings.setting(
                                                    "bleed_seconds",
                                                    Codec.doubleRange(1, 3600),
                                                    DEFAULT.bleedSeconds)
                                            .forGetter(DownedConfig::bleedSeconds),
                                    Settings.setting(
                                                    "help_seconds",
                                                    Codec.doubleRange(0, 60),
                                                    DEFAULT.helpSeconds)
                                            .forGetter(DownedConfig::helpSeconds),
                                    Settings.setting(
                                                    "risen_health_percent",
                                                    Codec.doubleRange(1, 100),
                                                    DEFAULT.risenHealthPercent)
                                            .forGetter(DownedConfig::risenHealthPercent),
                                    Settings.setting(
                                                    "again_minutes",
                                                    Codec.doubleRange(0, 1440),
                                                    DEFAULT.againMinutes)
                                            .forGetter(DownedConfig::againMinutes),
                                    Settings.setting(
                                                    "again_factor",
                                                    Codec.doubleRange(1, 10),
                                                    DEFAULT.againFactor)
                                            .forGetter(DownedConfig::againFactor),
                                    Settings.setting(
                                                    "crawl_speed_percent",
                                                    Codec.doubleRange(0, 100),
                                                    DEFAULT.crawlSpeedPercent)
                                            .forGetter(DownedConfig::crawlSpeedPercent),
                                    Settings.setting(
                                                    "give_up_seconds",
                                                    Codec.doubleRange(0, 10),
                                                    DEFAULT.giveUpSeconds)
                                            .forGetter(DownedConfig::giveUpSeconds))
                            .apply(i, DownedConfig::new));
}
