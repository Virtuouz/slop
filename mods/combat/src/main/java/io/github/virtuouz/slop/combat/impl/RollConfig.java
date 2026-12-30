package io.github.virtuouz.slop.combat.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/** The roll's part of {@code config/slop_combat.json}. */
public record RollConfig(
        double cost,
        double protectionSeconds,
        double seconds,
        double distance,
        double restSeconds) {
    public static final RollConfig DEFAULT = new RollConfig(25, 0.3, 0.4, 3.5, 0.4);

    static final MapCodec<RollConfig> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    setting("roll_cost", 0, 10_000, DEFAULT.cost())
                                            .forGetter(RollConfig::cost),
                                    setting(
                                                    "roll_protection_seconds",
                                                    0,
                                                    2,
                                                    DEFAULT.protectionSeconds())
                                            .forGetter(RollConfig::protectionSeconds),
                                    setting("roll_seconds", 0.1, 2, DEFAULT.seconds())
                                            .forGetter(RollConfig::seconds),
                                    setting("roll_distance", 0, 8, DEFAULT.distance())
                                            .forGetter(RollConfig::distance),
                                    setting("roll_rest_seconds", 0, 10, DEFAULT.restSeconds())
                                            .forGetter(RollConfig::restSeconds))
                            .apply(i, RollConfig::new));

    /** The same roll for another price. */
    RollConfig costing(double factor) {
        return new RollConfig(cost * factor, protectionSeconds, seconds, distance, restSeconds);
    }

    public int ticks() {
        return (int) Math.max(1, Math.round(seconds * 20));
    }

    public int protectedTicks() {
        return (int) Math.round(protectionSeconds * 20);
    }

    public int restTicks() {
        return (int) Math.round(restSeconds * 20);
    }

    private static MapCodec<Double> setting(String name, double min, double max, double otherwise) {
        Codec<Double> codec =
                Codec.DOUBLE.validate(value ->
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
        return Settings.setting(name, codec, otherwise);
    }
}
