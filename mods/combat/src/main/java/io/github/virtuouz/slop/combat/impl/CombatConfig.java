package io.github.virtuouz.slop.combat.impl;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.dual.DualSettings;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.Set;

/**
 * {@code config/slop_combat.json}.
 *
 * @param version of the file, which {@link #UPGRADE} goes by
 * @param abilitySwapLock seconds after an ability in which those of other kinds of weapon are shut
 */
public record CombatConfig(
        int version,
        double staminaMax,
        double staminaPerSecond,
        double staminaDelaySeconds,
        double heavyCost,
        double heavyHoldSeconds,
        RollConfig roll,
        BlockSettings block,
        StaggerSettings stagger,
        DualSettings dual,
        double abilitySwapLock,
        boolean lockAbilitiesOnSwap,
        boolean earlyMobMovement,
        double knightTempo) {
    /** Version 2 made the roll faster. A roll the owner set up otherwise stays as it is. */
    static final ConfigFile.Upgrade UPGRADE =
            new ConfigFile.Upgrade(
                    2,
                    Set.of(),
                    0,
                    file -> {
                        forget(file, "roll_seconds", 0.6);
                        forget(file, "roll_rest_seconds", 0.2);
                    });

    public static final CombatConfig DEFAULT =
            new CombatConfig(
                    UPGRADE.version(),
                    100,
                    20,
                    1,
                    20,
                    0.3,
                    RollConfig.DEFAULT,
                    BlockSettings.DEFAULT,
                    StaggerSettings.DEFAULT,
                    DualSettings.DEFAULT,
                    3,
                    false,
                    false,
                    .8);

    public static final Codec<CombatConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("config_version", Codec.INT, DEFAULT.version)
                                            .forGetter(CombatConfig::version),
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
                                            .forGetter(CombatConfig::stagger),
                                    Settings.setting("dual", DualSettings.CODEC, DEFAULT.dual())
                                            .forGetter(CombatConfig::dual),
                                    Settings.setting(
                                                    "ability_swap_lock",
                                                    number("ability_swap_lock", 0, 60),
                                                    DEFAULT.abilitySwapLock())
                                            .forGetter(CombatConfig::abilitySwapLock),
                                    Settings.setting(
                                                    "lock_abilities_on_swap",
                                                    Codec.BOOL,
                                                    DEFAULT.lockAbilitiesOnSwap())
                                            .forGetter(CombatConfig::lockAbilitiesOnSwap),
                                    Settings.setting(
                                                    "early_mob_movement",
                                                    Codec.BOOL,
                                                    DEFAULT.earlyMobMovement())
                                            .forGetter(CombatConfig::earlyMobMovement),
                                    Settings.setting(
                                                    "knight_tempo",
                                                    number("knight_tempo", .6, 1),
                                                    DEFAULT.knightTempo())
                                            .forGetter(CombatConfig::knightTempo))
                            .apply(i, CombatConfig::new));

    static ConfigFile<CombatConfig> file;

    public static void register() {
        file = ConfigFile.register(SlopCombat.MOD_ID, CODEC, DEFAULT, UPGRADE);
    }

    public static RollConfig baseRoll() {
        return file == null ? RollConfig.DEFAULT : get().roll();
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

    public int holdTicks() {
        return (int) Math.round(heavyHoldSeconds * 20);
    }

    /** Drops a setting that still has its old default, so that it takes the new one. */
    private static void forget(JsonObject file, String name, double old) {
        if (file.get(name) instanceof JsonPrimitive value
                && value.isNumber()
                && value.getAsDouble() == old) {
            file.remove(name);
        }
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
