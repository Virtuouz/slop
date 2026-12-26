package io.github.virtuouz.slop.bosses.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * Celophane's Doom, as {@code config/slop_bosses.json} had it before her numbers moved into {@code
 * data/slop_bosses/boss_fight/celophane.json}. What a server's owner changed is what differs from
 * the defaults here. So these stay as they were then, whatever becomes of her fight.
 *
 * @param hitsPerHand ranged hits that bring one raised hand down
 * @param oneHandStrength what is left of the pull with one hand down
 * @param warningSeconds from the star going out to the hole
 * @param pauseSeconds after a Doom until the next
 * @param height of the hole above the ground, in blocks
 * @param distance of the hole from the middle of the arena, on the side away from her
 * @param beamSeconds from one of her face beams to the next while she casts, 0 for none
 */
public record DoomSettings(
        int hitsPerHand,
        double oneHandStrength,
        double warningSeconds,
        double pauseSeconds,
        double height,
        double distance,
        double beamSeconds) {
    public static final DoomSettings DEFAULT = new DoomSettings(5, 2.0 / 3, 3, 60, 30, 24, 12);

    static final Codec<DoomSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "hits_per_hand",
                                                    Codec.intRange(1, 100),
                                                    DEFAULT.hitsPerHand)
                                            .forGetter(DoomSettings::hitsPerHand),
                                    number("one_hand_strength", 0, 1, DEFAULT.oneHandStrength)
                                            .forGetter(DoomSettings::oneHandStrength),
                                    number("warning_seconds", 0, 30, DEFAULT.warningSeconds)
                                            .forGetter(DoomSettings::warningSeconds),
                                    number("pause_seconds", 0, 3600, DEFAULT.pauseSeconds)
                                            .forGetter(DoomSettings::pauseSeconds),
                                    number("height", 8, 100, DEFAULT.height)
                                            .forGetter(DoomSettings::height),
                                    number("distance", 0, 100, DEFAULT.distance)
                                            .forGetter(DoomSettings::distance),
                                    number("beam_seconds", 0, 600, DEFAULT.beamSeconds)
                                            .forGetter(DoomSettings::beamSeconds))
                            .apply(i, DoomSettings::new));

    private static com.mojang.serialization.MapCodec<Double> number(
            String name, double min, double max, double usual) {
        return Settings.setting(name, Codec.doubleRange(min, max), usual);
    }
}
