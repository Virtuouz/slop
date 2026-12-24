package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * Whom a mob with a tier fights: the player who did it the most damage lately.
 *
 * @param memorySeconds how long damage counts
 * @param switchRatio how many times the present target's damage another player needs to take over
 * @param bossMinDamagePercent of its health, which that player must also have done to a miniboss
 * @param minDamagePercent the same for the other tiers
 * @param holdSeconds how long it stays with a new target at least
 * @param unreachableSeconds after which a target it can't get at loses its place
 * @param fightSeconds how long a player who hurt it, or was hurt by it, stays in the fight
 */
public record AggroSettings(
        boolean enabled,
        double memorySeconds,
        double switchRatio,
        double bossMinDamagePercent,
        double minDamagePercent,
        double holdSeconds,
        double bossHoldSeconds,
        double unreachableSeconds,
        double fightSeconds) {
    static final AggroSettings DEFAULT = new AggroSettings(true, 10, 1.3, 3, 10, 4, 6, 8, 20);

    static final Codec<AggroSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("enabled", Codec.BOOL, DEFAULT.enabled)
                                            .forGetter(AggroSettings::enabled),
                                    Settings.setting(
                                                    "memory_seconds",
                                                    Numbers.POSITIVE,
                                                    DEFAULT.memorySeconds)
                                            .forGetter(AggroSettings::memorySeconds),
                                    Settings.setting(
                                                    "switch_ratio",
                                                    Numbers.POSITIVE,
                                                    DEFAULT.switchRatio)
                                            .forGetter(AggroSettings::switchRatio),
                                    Settings.setting(
                                                    "boss_min_damage_percent",
                                                    Numbers.PERCENT,
                                                    DEFAULT.bossMinDamagePercent)
                                            .forGetter(AggroSettings::bossMinDamagePercent),
                                    Settings.setting(
                                                    "min_damage_percent",
                                                    Numbers.PERCENT,
                                                    DEFAULT.minDamagePercent)
                                            .forGetter(AggroSettings::minDamagePercent),
                                    Settings.setting(
                                                    "hold_seconds",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.holdSeconds)
                                            .forGetter(AggroSettings::holdSeconds),
                                    Settings.setting(
                                                    "boss_hold_seconds",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.bossHoldSeconds)
                                            .forGetter(AggroSettings::bossHoldSeconds),
                                    Settings.setting(
                                                    "unreachable_seconds",
                                                    Numbers.POSITIVE,
                                                    DEFAULT.unreachableSeconds)
                                            .forGetter(AggroSettings::unreachableSeconds),
                                    Settings.setting(
                                                    "fight_seconds",
                                                    Numbers.POSITIVE,
                                                    DEFAULT.fightSeconds)
                                            .forGetter(AggroSettings::fightSeconds))
                            .apply(i, AggroSettings::new));
}
