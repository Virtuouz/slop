package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * What the Diamond skeleton throws in place of an arrow. The defaults are the numbers of the bow it
 * replaces.
 *
 * @param damage the base damage, as an arrow's: what it does on impact is this times its speed,
 *     before the tier's bonus and the armor
 * @param speed blocks a tick as it leaves the hand
 * @param windupSeconds how long the arm is drawn back before it leaves
 * @param pauseSeconds from a throw to the next wind-up, on Easy and Normal
 * @param hardPauseSeconds the same on Hard
 * @param range how near he walks up to before he stands and throws
 */
public record BoneShardSettings(
        double damage,
        double speed,
        double windupSeconds,
        double pauseSeconds,
        double hardPauseSeconds,
        double range) {
    static final BoneShardSettings DEFAULT = new BoneShardSettings(2, 1.6, 1, 2, 1, 15);

    static final Codec<BoneShardSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("damage", Numbers.NOT_NEGATIVE, DEFAULT.damage)
                                            .forGetter(BoneShardSettings::damage),
                                    Settings.setting(
                                                    "speed",
                                                    Codec.doubleRange(0.2, 4),
                                                    DEFAULT.speed)
                                            .forGetter(BoneShardSettings::speed),
                                    Settings.setting(
                                                    "windup_seconds",
                                                    Codec.doubleRange(0.25, 10),
                                                    DEFAULT.windupSeconds)
                                            .forGetter(BoneShardSettings::windupSeconds),
                                    Settings.setting(
                                                    "pause_seconds",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.pauseSeconds)
                                            .forGetter(BoneShardSettings::pauseSeconds),
                                    Settings.setting(
                                                    "hard_pause_seconds",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.hardPauseSeconds)
                                            .forGetter(BoneShardSettings::hardPauseSeconds),
                                    Settings.setting("range", Numbers.POSITIVE, DEFAULT.range)
                                            .forGetter(BoneShardSettings::range))
                            .apply(i, BoneShardSettings::new));
}
