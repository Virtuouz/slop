package io.github.virtuouz.slop.bosses.morwenna;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.pillar.PillarSpec;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * The dance of the flame pillars. Distances are in blocks.
 *
 * @param beatSeconds from one wave of a hand to the next, and the warning of a pillar
 * @param fastBeatSeconds what the beat quickens to by the end of a dance, late in the fight
 * @param seconds how long the waves go on
 * @param firstSeconds after her arrival until the first dance at the earliest
 * @param pauseSeconds from the end of one dance to the next
 * @param recoverySeconds how long she stands spent after it
 * @param range she begins it with her target this near
 * @param swayDegrees how far she turns toward each side, so that a pillar is on the waving hand's
 * @param pillar each wave's. Its warning is the beat
 */
public record DanceSettings(
        double beatSeconds,
        double fastBeatSeconds,
        double seconds,
        double firstSeconds,
        double pauseSeconds,
        double recoverySeconds,
        double range,
        double swayDegrees,
        double ringRadius,
        int ringPillars,
        PillarSpec pillar) {

    public static final DanceSettings DEFAULT =
            new DanceSettings(
                    0.8,
                    0.65,
                    10,
                    3,
                    15,
                    3,
                    24,
                    20,
                    6,
                    10,
                    new PillarSpec("black_flame", 2, 6, 0.8, 0.2, 1.5, 0.4, 6, 0.75, 4, 0.4));

    static final Codec<DanceSettings> CODEC = codec(DEFAULT);

    private static Codec<DanceSettings> codec(DanceSettings d) {
        Codec<Double> seconds = Codec.doubleRange(0, 600);
        // The animation is made for 0.8, and waves faster than this couldn't be read.
        Codec<Double> beat = Codec.doubleRange(0.4, 3);
        return RecordCodecBuilder.create(i ->
                i.group(
                                Settings.setting("beat_seconds", beat, d.beatSeconds)
                                        .forGetter(DanceSettings::beatSeconds),
                                Settings.setting("fast_beat_seconds", beat, d.fastBeatSeconds)
                                        .forGetter(DanceSettings::fastBeatSeconds),
                                Settings.setting("seconds", seconds, d.seconds)
                                        .forGetter(DanceSettings::seconds),
                                Settings.setting("first_seconds", seconds, d.firstSeconds)
                                        .forGetter(DanceSettings::firstSeconds),
                                Settings.setting("pause_seconds", seconds, d.pauseSeconds)
                                        .forGetter(DanceSettings::pauseSeconds),
                                Settings.setting("recovery_seconds", seconds, d.recoverySeconds)
                                        .forGetter(DanceSettings::recoverySeconds),
                                Settings.setting("range", Codec.doubleRange(1, 128), d.range)
                                        .forGetter(DanceSettings::range),
                                Settings.setting(
                                                "sway_degrees",
                                                Codec.doubleRange(0, 90),
                                                d.swayDegrees)
                                        .forGetter(DanceSettings::swayDegrees),
                                Settings.setting(
                                                "ring_radius",
                                                Codec.doubleRange(1, 32),
                                                d.ringRadius)
                                        .forGetter(DanceSettings::ringRadius),
                                Settings.setting(
                                                "ring_pillars",
                                                Codec.intRange(0, 64),
                                                d.ringPillars)
                                        .forGetter(DanceSettings::ringPillars),
                                Settings.setting("pillar", PillarSpec.codec(d.pillar), d.pillar)
                                        .forGetter(DanceSettings::pillar))
                        .apply(i, DanceSettings::new));
    }
}
