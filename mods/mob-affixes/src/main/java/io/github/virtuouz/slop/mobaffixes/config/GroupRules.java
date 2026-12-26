package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * A boss's fight with more than one player. The extra players are those beyond the first who have
 * hurt it and are still there.
 *
 * @param healthPerExtraPlayer percent more health for each, or 0 for none. No player loses blows to
 *     another, so four do about four times the damage of one
 * @param combatHealthPerExtraPlayer the same with Slop Combat installed, instead of the one above
 * @param maxExtraPlayers no more than these count, for health, thresholds and followers
 * @param thresholdPerExtraPlayer percent that damage needed for something grows by for each
 * @param rewardDamagePercent everyone who did this share of the damage gets their own drops, or 0
 *     for one set for the last hit
 * @param calmSeconds after this long with nobody left it calms down, or 0 for never
 * @param calmRange how far away still counts as there
 * @param calmHealPercent of its health that a calm boss gets back each second
 */
public record GroupRules(
        double healthPerExtraPlayer,
        double combatHealthPerExtraPlayer,
        int maxExtraPlayers,
        double thresholdPerExtraPlayer,
        double rewardDamagePercent,
        double calmSeconds,
        double calmRange,
        double calmHealPercent) {

    static final GroupRules DEFAULT = new GroupRules(100, 100, 4, 60, 0, 30, 64, 5);

    static final Codec<GroupRules> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "health_percent_per_extra_player",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.healthPerExtraPlayer)
                                            .forGetter(GroupRules::healthPerExtraPlayer),
                                    Settings.setting(
                                                    "combat_health_percent_per_extra_player",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.combatHealthPerExtraPlayer)
                                            .forGetter(GroupRules::combatHealthPerExtraPlayer),
                                    Settings.setting(
                                                    "max_extra_players",
                                                    Codec.intRange(0, 100),
                                                    DEFAULT.maxExtraPlayers)
                                            .forGetter(GroupRules::maxExtraPlayers),
                                    Settings.setting(
                                                    "threshold_percent_per_extra_player",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.thresholdPerExtraPlayer)
                                            .forGetter(GroupRules::thresholdPerExtraPlayer),
                                    Settings.setting(
                                                    "reward_min_damage_percent",
                                                    Numbers.PERCENT,
                                                    DEFAULT.rewardDamagePercent)
                                            .forGetter(GroupRules::rewardDamagePercent),
                                    Settings.setting(
                                                    "calm_seconds",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.calmSeconds)
                                            .forGetter(GroupRules::calmSeconds),
                                    Settings.setting(
                                                    "calm_range",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.calmRange)
                                            .forGetter(GroupRules::calmRange),
                                    Settings.setting(
                                                    "calm_heal_percent_per_second",
                                                    Numbers.POSITIVE,
                                                    DEFAULT.calmHealPercent)
                                            .forGetter(GroupRules::calmHealPercent))
                            .apply(i, GroupRules::new));

    /** Percent more health for each extra player, with or without the combat engine. */
    public double health(boolean combat) {
        return combat ? combatHealthPerExtraPlayer : healthPerExtraPlayer;
    }
}
