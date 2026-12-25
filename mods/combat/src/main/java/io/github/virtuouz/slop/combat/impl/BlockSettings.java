package io.github.virtuouz.slop.combat.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * The {@code block} part of {@code config/slop_combat.json}. A weapon's angle and the part it
 * prevents aren't here: they belong to its moveset.
 *
 * @param costBase what every block costs, before the damage
 * @param costPerDamage added for each point of damage prevented
 * @param minCostFactor the least that armor and weapon together leave of a weapon block's cost
 * @param maxReduction the most that a weapon's block prevents with their help
 * @param shieldCostFactor the part of the cost a shield pays
 * @param shieldAngle never below vanilla's 180, so that a shield is never worse
 * @param moveSpeed the speed while blocking with a weapon, as a part of the normal one
 */
public record BlockSettings(
        double costBase,
        double costPerDamage,
        double costMax,
        double minCostFactor,
        double maxReduction,
        double shieldCostFactor,
        double shieldAngle,
        double perfectSeconds,
        double shieldPerfectSeconds,
        double rearmSeconds,
        double guardBreakSeconds,
        double moveSpeed,
        double perfectStagger) {
    public static final BlockSettings DEFAULT =
            new BlockSettings(5, 1, 40, 0.5, 0.8, 0.5, 180, 0.25, 0.35, 0.5, 1, 0.5, 15);

    public static final Codec<BlockSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    of("cost_base", 0, 10_000, DEFAULT.costBase())
                                            .forGetter(BlockSettings::costBase),
                                    of("cost_per_damage", 0, 1000, DEFAULT.costPerDamage())
                                            .forGetter(BlockSettings::costPerDamage),
                                    of("cost_max", 0, 10_000, DEFAULT.costMax())
                                            .forGetter(BlockSettings::costMax),
                                    of("min_cost_factor", 0, 1, DEFAULT.minCostFactor())
                                            .forGetter(BlockSettings::minCostFactor),
                                    of("max_reduction", 0, 1, DEFAULT.maxReduction())
                                            .forGetter(BlockSettings::maxReduction),
                                    of("shield_cost_factor", 0, 1, DEFAULT.shieldCostFactor())
                                            .forGetter(BlockSettings::shieldCostFactor),
                                    of("shield_angle", 180, 360, DEFAULT.shieldAngle())
                                            .forGetter(BlockSettings::shieldAngle),
                                    of("perfect_seconds", 0, 5, DEFAULT.perfectSeconds())
                                            .forGetter(BlockSettings::perfectSeconds),
                                    of(
                                                    "shield_perfect_seconds",
                                                    0,
                                                    5,
                                                    DEFAULT.shieldPerfectSeconds())
                                            .forGetter(BlockSettings::shieldPerfectSeconds),
                                    of("rearm_seconds", 0, 10, DEFAULT.rearmSeconds())
                                            .forGetter(BlockSettings::rearmSeconds),
                                    of("guard_break_seconds", 0, 60, DEFAULT.guardBreakSeconds())
                                            .forGetter(BlockSettings::guardBreakSeconds),
                                    of("move_speed", 0, 1, DEFAULT.moveSpeed())
                                            .forGetter(BlockSettings::moveSpeed),
                                    of("perfect_stagger", 0, 1000, DEFAULT.perfectStagger())
                                            .forGetter(BlockSettings::perfectStagger))
                            .apply(i, BlockSettings::new));

    private static MapCodec<Double> of(String name, double min, double max, double fallback) {
        Codec<Double> number =
                Codec.DOUBLE.validate(value ->
                        value >= min && value <= max
                                ? DataResult.success(value)
                                : DataResult.error(() ->
                                        "block."
                                                + name
                                                + ": must be from "
                                                + min
                                                + " to "
                                                + max
                                                + ", but is "
                                                + value));
        return Settings.setting(name, number, fallback);
    }
}
