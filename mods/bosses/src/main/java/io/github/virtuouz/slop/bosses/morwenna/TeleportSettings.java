package io.github.virtuouz.slop.bosses.morwenna;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * Sinking into her pool and rising elsewhere. Distances are in blocks.
 *
 * @param pauseSeconds from rising to the next time at the earliest
 * @param closeRange players this near make her leave
 * @param closeSeconds after being that near for so long
 * @param closeDamageShare or after losing this share of her health to them in a few seconds
 * @param minDistance she rises at least this far from the nearest player
 * @param maxDistance and at most this far
 * @param arenaRadius and no farther than this from her place
 * @param poolSeconds how long the pool she left stays dangerous
 * @param poolRadius how far its hands reach
 * @param poolDamage what they do to whoever they hold, each second
 * @param answerRadius when there is nowhere to go, pillars close round her this far out, and two
 *     blocks farther
 * @param answerPauseSeconds and not again for this long
 * @param decoys further pools that open with the true one, late in the fight
 */
public record TeleportSettings(
        double downSeconds,
        double goneSeconds,
        double upSeconds,
        double pauseSeconds,
        double closeRange,
        double closeSeconds,
        double closeDamageShare,
        double minDistance,
        double maxDistance,
        double arenaRadius,
        double poolSeconds,
        double poolRadius,
        double poolDamage,
        int decoys,
        double answerRadius,
        double answerPauseSeconds) {

    public static final TeleportSettings DEFAULT =
            new TeleportSettings(0.8, 0.6, 1, 12, 7, 4, 0.06, 10, 16, 24, 4, 3, 2, 2, 2.5, 8);

    static final Codec<TeleportSettings> CODEC = codec(DEFAULT);

    private static Codec<TeleportSettings> codec(TeleportSettings d) {
        Codec<Double> seconds = Codec.doubleRange(0, 600);
        Codec<Double> distance = Codec.doubleRange(0, 128);
        return RecordCodecBuilder.create(i ->
                i.group(
                                Settings.setting("down_seconds", seconds, d.downSeconds)
                                        .forGetter(TeleportSettings::downSeconds),
                                Settings.setting("gone_seconds", seconds, d.goneSeconds)
                                        .forGetter(TeleportSettings::goneSeconds),
                                Settings.setting("up_seconds", seconds, d.upSeconds)
                                        .forGetter(TeleportSettings::upSeconds),
                                Settings.setting("pause_seconds", seconds, d.pauseSeconds)
                                        .forGetter(TeleportSettings::pauseSeconds),
                                Settings.setting("close_range", distance, d.closeRange)
                                        .forGetter(TeleportSettings::closeRange),
                                Settings.setting("close_seconds", seconds, d.closeSeconds)
                                        .forGetter(TeleportSettings::closeSeconds),
                                Settings.setting(
                                                "close_damage_share",
                                                Codec.doubleRange(0.001, 1),
                                                d.closeDamageShare)
                                        .forGetter(TeleportSettings::closeDamageShare),
                                Settings.setting("min_distance", distance, d.minDistance)
                                        .forGetter(TeleportSettings::minDistance),
                                Settings.setting("max_distance", distance, d.maxDistance)
                                        .forGetter(TeleportSettings::maxDistance),
                                Settings.setting("arena_radius", distance, d.arenaRadius)
                                        .forGetter(TeleportSettings::arenaRadius),
                                Settings.setting("pool_seconds", seconds, d.poolSeconds)
                                        .forGetter(TeleportSettings::poolSeconds),
                                Settings.setting("pool_radius", distance, d.poolRadius)
                                        .forGetter(TeleportSettings::poolRadius),
                                Settings.setting(
                                                "pool_damage",
                                                Codec.doubleRange(0, 1000),
                                                d.poolDamage)
                                        .forGetter(TeleportSettings::poolDamage),
                                Settings.setting("decoys", Codec.intRange(0, 8), d.decoys)
                                        .forGetter(TeleportSettings::decoys),
                                Settings.setting("answer_radius", distance, d.answerRadius)
                                        .forGetter(TeleportSettings::answerRadius),
                                Settings.setting(
                                                "answer_pause_seconds",
                                                seconds,
                                                d.answerPauseSeconds)
                                        .forGetter(TeleportSettings::answerPauseSeconds))
                        .apply(i, TeleportSettings::new));
    }
}
