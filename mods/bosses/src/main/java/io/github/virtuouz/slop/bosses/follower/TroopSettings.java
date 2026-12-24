package io.github.virtuouz.slop.bosses.follower;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * How one boss's followers act together.
 *
 * @param attackers how many may attack at once
 * @param attackPauseSeconds nobody starts to attack this long after a turn ends
 * @param reviveSeconds how long reviving takes
 * @param reviveBreakShare reviving is broken off once the boss loses this share of its health in it
 * @param revivePauseSeconds no new reviving this long after the last one ended
 * @param stayBehindSeconds how long they are slow to follow after the boss was elsewhere at once
 * @param stuckSeconds one that gets no nearer for this long is put beside the boss
 */
public record TroopSettings(
        int attackers,
        double attackPauseSeconds,
        double reviveSeconds,
        double reviveBreakShare,
        double revivePauseSeconds,
        double stayBehindSeconds,
        double stuckSeconds) {

    static Codec<TroopSettings> codec(TroopSettings d) {
        Codec<Double> seconds = Codec.doubleRange(0, 600);
        return RecordCodecBuilder.create(i ->
                i.group(
                                Settings.setting("attackers", Codec.intRange(0, 16), d.attackers)
                                        .forGetter(TroopSettings::attackers),
                                Settings.setting(
                                                "attack_pause_seconds",
                                                seconds,
                                                d.attackPauseSeconds)
                                        .forGetter(TroopSettings::attackPauseSeconds),
                                Settings.setting("revive_seconds", seconds, d.reviveSeconds)
                                        .forGetter(TroopSettings::reviveSeconds),
                                Settings.setting(
                                                "revive_break_share",
                                                Codec.doubleRange(0, 1),
                                                d.reviveBreakShare)
                                        .forGetter(TroopSettings::reviveBreakShare),
                                Settings.setting(
                                                "revive_pause_seconds",
                                                seconds,
                                                d.revivePauseSeconds)
                                        .forGetter(TroopSettings::revivePauseSeconds),
                                Settings.setting(
                                                "stay_behind_seconds", seconds, d.stayBehindSeconds)
                                        .forGetter(TroopSettings::stayBehindSeconds),
                                Settings.setting("stuck_seconds", seconds, d.stuckSeconds)
                                        .forGetter(TroopSettings::stuckSeconds))
                        .apply(i, TroopSettings::new));
    }
}
