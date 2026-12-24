package io.github.virtuouz.slop.combat.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;

/** {@code config/slop_combat.json}. */
public record CombatConfig(
        double staminaMax,
        double staminaPerSecond,
        double staminaDelaySeconds,
        double heavyCost,
        double heavyHoldSeconds,
        RollConfig roll,
        BlockSettings block,
        StaggerSettings stagger) {
    public static final CombatConfig DEFAULT =
            new CombatConfig(
                    100,
                    20,
                    1,
                    20,
                    0.3,
                    RollConfig.DEFAULT,
                    BlockSettings.DEFAULT,
                    StaggerSettings.DEFAULT);

    public static final Codec<CombatConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "stamina_max",
                                                    number("stamina_max", 1, 10_000),
                                                    DEFAULT.staminaMax())
                                            .forGetter(CombatConfig::staminaMax),
                                    Settings.setting(
                                                    "stamina_per_second",
                                                    number("stamina_per_second", 0, 10_000),
                                                    DEFAULT.staminaPerSecond())
                                            .forGetter(CombatConfig::staminaPerSecond),
                                    Settings.setting(
                                                    "stamina_delay_seconds",
                                                    number("stamina_delay_seconds", 0, 60),
                                                    DEFAULT.staminaDelaySeconds())
                                            .forGetter(CombatConfig::staminaDelaySeconds),
                                    Settings.setting(
                                                    "heavy_cost",
                                                    number("heavy_cost", 0, 10_000),
                                                    DEFAULT.heavyCost())
                                            .forGetter(CombatConfig::heavyCost),
                                    Settings.setting(
                                                    "heavy_hold_seconds",
                                                    number("heavy_hold_seconds", 0.1, 2),
                                                    DEFAULT.heavyHoldSeconds())
                                            .forGetter(CombatConfig::heavyHoldSeconds),
                                    RollConfig.CODEC.forGetter(CombatConfig::roll),
                                    Settings.setting("block", BlockSettings.CODEC, DEFAULT.block())
                                            .forGetter(CombatConfig::block),
                                    Settings.setting(
                                                    "stagger",
                                                    StaggerSettings.CODEC,
                                                    DEFAULT.stagger())
                                            .forGetter(CombatConfig::stagger))
                            .apply(i, CombatConfig::new));

    private static ConfigFile<CombatConfig> file;

    public static void register() {
        file = ConfigFile.register(SlopCombat.MOD_ID, CODEC, DEFAULT);
    }

    public static CombatConfig get() {
        return file.get();
    }

    double perTick() {
        return staminaPerSecond / 20;
    }

    double delayTicks() {
        return staminaDelaySeconds * 20;
    }

    int holdTicks() {
        return (int) Math.round(heavyHoldSeconds * 20);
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
