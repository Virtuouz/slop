package io.github.virtuouz.slop.bosses.follower;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * One follower kind's numbers.
 *
 * @param count how many of it a boss has
 * @param health for one player
 * @param healthPerPlayer percent of it more for each further player in the fight
 * @param reviveHealth the share of its health a revived one comes back with
 * @param returnSeconds after how long one that is gone for a while comes back
 */
public record FollowerSettings(
        int count,
        double health,
        double healthPerPlayer,
        double reviveHealth,
        double returnSeconds) {

    static Codec<FollowerSettings> codec(FollowerSettings d) {
        return RecordCodecBuilder.create(i ->
                i.group(
                                Settings.setting("count", Codec.intRange(0, 16), d.count)
                                        .forGetter(FollowerSettings::count),
                                Settings.setting("health", Codec.doubleRange(1, 200), d.health)
                                        .forGetter(FollowerSettings::health),
                                Settings.setting(
                                                "health_per_player",
                                                Codec.doubleRange(0, 100),
                                                d.healthPerPlayer)
                                        .forGetter(FollowerSettings::healthPerPlayer),
                                Settings.setting(
                                                "revive_health",
                                                Codec.doubleRange(0.05, 1),
                                                d.reviveHealth)
                                        .forGetter(FollowerSettings::reviveHealth),
                                Settings.setting(
                                                "return_seconds",
                                                Codec.doubleRange(1, 600),
                                                d.returnSeconds)
                                        .forGetter(FollowerSettings::returnSeconds))
                        .apply(i, FollowerSettings::new));
    }
}
