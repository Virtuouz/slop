package io.github.virtuouz.slop.combat.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * The {@code stagger} part of {@code config/slop_combat.json}. What an attack adds isn't here: a
 * heavy attack's points belong to its moveset, a perfect block's to the {@code block} part.
 *
 * @param vanillaBar the bar of a vanilla boss, for one player
 * @param perExtraPlayer how much of that each further player adds
 * @param playerMemorySeconds how long after their last hit a player still counts
 * @param stunSeconds how long a full bar stops a vanilla boss
 * @param stunDamage the factor on what it takes meanwhile
 * @param fullHoldSeconds how long a full bar waits for its mob's weak state
 * @param interruptSeconds how long a blow that interrupts keeps an ordinary creature from acting
 */
public record StaggerSettings(
        double vanillaBar,
        double perExtraPlayer,
        double maxExtraPlayers,
        double playerMemorySeconds,
        double fallPerSecond,
        double fallDelaySeconds,
        double stunSeconds,
        double stunDamage,
        double fullHoldSeconds,
        double interruptSeconds,
        KnockdownSettings knockdown) {
    public static final StaggerSettings DEFAULT =
            new StaggerSettings(100, 0.5, 4, 60, 3, 8, 3, 1.25, 60, 0.5, KnockdownSettings.DEFAULT);

    public static final Codec<StaggerSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    of("vanilla_bar", 1, 100_000, DEFAULT.vanillaBar())
                                            .forGetter(StaggerSettings::vanillaBar),
                                    of("per_extra_player", 0, 10, DEFAULT.perExtraPlayer())
                                            .forGetter(StaggerSettings::perExtraPlayer),
                                    of("max_extra_players", 0, 100, DEFAULT.maxExtraPlayers())
                                            .forGetter(StaggerSettings::maxExtraPlayers),
                                    of(
                                                    "player_memory_seconds",
                                                    1,
                                                    3600,
                                                    DEFAULT.playerMemorySeconds())
                                            .forGetter(StaggerSettings::playerMemorySeconds),
                                    of("fall_per_second", 0, 100_000, DEFAULT.fallPerSecond())
                                            .forGetter(StaggerSettings::fallPerSecond),
                                    of("fall_delay_seconds", 0, 3600, DEFAULT.fallDelaySeconds())
                                            .forGetter(StaggerSettings::fallDelaySeconds),
                                    of("stun_seconds", 0, 60, DEFAULT.stunSeconds())
                                            .forGetter(StaggerSettings::stunSeconds),
                                    of("stun_damage", 0, 100, DEFAULT.stunDamage())
                                            .forGetter(StaggerSettings::stunDamage),
                                    of("full_hold_seconds", 1, 3600, DEFAULT.fullHoldSeconds())
                                            .forGetter(StaggerSettings::fullHoldSeconds),
                                    of("interrupt_seconds", 0, 10, DEFAULT.interruptSeconds())
                                            .forGetter(StaggerSettings::interruptSeconds),
                                    Settings.setting(
                                                    "knockdown",
                                                    KnockdownSettings.CODEC,
                                                    DEFAULT.knockdown())
                                            .forGetter(StaggerSettings::knockdown))
                            .apply(i, StaggerSettings::new));

    /** The size of a bar for so many players, from its size for one. */
    double size(double forOne, int players) {
        double extra = Math.clamp(players - 1, 0, Math.floor(maxExtraPlayers));
        return forOne * (1 + perExtraPlayer * extra);
    }

    private static MapCodec<Double> of(String name, double min, double max, double fallback) {
        Codec<Double> number =
                Codec.DOUBLE.validate(value ->
                        value >= min && value <= max
                                ? DataResult.success(value)
                                : DataResult.error(() ->
                                        "stagger."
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
