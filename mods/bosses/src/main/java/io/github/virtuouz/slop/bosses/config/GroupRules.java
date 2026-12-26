package io.github.virtuouz.slop.bosses.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * A fight with more than one player, and what happens when everyone is gone. The extra players are
 * those beyond the first who have hurt the boss and are still there.
 *
 * @param healthPerExtraPlayer percent more health for each. None loses blows to another, so four do
 *     about four times the damage of one
 * @param combatHealthPerExtraPlayer the same with Slop Combat installed, instead of the one above
 * @param maxExtraPlayers no more than these count
 * @param calmSeconds after this long with nobody left it gives up and returns to its place
 * @param healPercent of its health that a calm boss gets back each second
 */
public record GroupRules(
        double healthPerExtraPlayer,
        double combatHealthPerExtraPlayer,
        int maxExtraPlayers,
        double calmSeconds,
        double healPercent) {

    public static final GroupRules DEFAULT = new GroupRules(100, 100, 4, 30, 5);

    static final Codec<GroupRules> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "health_percent_per_extra_player",
                                                    BossConfig.number(0, 1000),
                                                    DEFAULT.healthPerExtraPlayer)
                                            .forGetter(GroupRules::healthPerExtraPlayer),
                                    Settings.setting(
                                                    "combat_health_percent_per_extra_player",
                                                    BossConfig.number(0, 1000),
                                                    DEFAULT.combatHealthPerExtraPlayer)
                                            .forGetter(GroupRules::combatHealthPerExtraPlayer),
                                    Settings.setting(
                                                    "max_extra_players",
                                                    Codec.intRange(0, 100),
                                                    DEFAULT.maxExtraPlayers)
                                            .forGetter(GroupRules::maxExtraPlayers),
                                    Settings.setting(
                                                    "calm_seconds",
                                                    BossConfig.number(0, 3600),
                                                    DEFAULT.calmSeconds)
                                            .forGetter(GroupRules::calmSeconds),
                                    Settings.setting(
                                                    "calm_heal_percent_per_second",
                                                    BossConfig.number(0.1, 100),
                                                    DEFAULT.healPercent)
                                            .forGetter(GroupRules::healPercent))
                            .apply(i, GroupRules::new));

    /** Percent more health for each extra player, with or without the combat engine. */
    public double health(boolean combat) {
        return combat ? combatHealthPerExtraPlayer : healthPerExtraPlayer;
    }
}
