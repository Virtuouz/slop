package io.github.virtuouz.slop.bosses.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * Celophane's quick lightning, as {@code config/slop_bosses.json} had it before her numbers moved
 * into {@code data/slop_bosses/boss_fight/celophane.json}. What a server's owner changed is what
 * differs from the defaults here. So these stay as they were then, whatever becomes of her fight.
 *
 * @param warningSeconds from the first sign to the strike
 * @param width of the ring and of what it hurts, in blocks
 * @param damage of one strike, before armor
 * @param pauseSeconds after a single strike until the next, 0 for no lightning at all
 * @param volley how many she casts in a row later in the fight
 * @param volleyPhase from which of her phases on
 * @param volleyPauseSeconds after such a row until the next
 * @param gapSeconds at least between two strikes of a row
 * @param lead how far ahead of a running player a strike of a row is aimed: 1 is where they are
 *     when it lands if they go on, 0 where they are now
 */
public record LightningSettings(
        double warningSeconds,
        double width,
        double damage,
        double pauseSeconds,
        int volley,
        int volleyPhase,
        double volleyPauseSeconds,
        double gapSeconds,
        double lead) {
    public static final LightningSettings DEFAULT =
            new LightningSettings(0.8, 2.5, 9, 4, 3, 1, 6, 0.6, 1);

    static final Codec<LightningSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    number("warning_seconds", 0.2, 10, DEFAULT.warningSeconds)
                                            .forGetter(LightningSettings::warningSeconds),
                                    number("width", 0.5, 16, DEFAULT.width)
                                            .forGetter(LightningSettings::width),
                                    number("damage", 0, 1000, DEFAULT.damage)
                                            .forGetter(LightningSettings::damage),
                                    number("pause_seconds", 0, 600, DEFAULT.pauseSeconds)
                                            .forGetter(LightningSettings::pauseSeconds),
                                    Settings.setting(
                                                    "volley", Codec.intRange(1, 20), DEFAULT.volley)
                                            .forGetter(LightningSettings::volley),
                                    Settings.setting(
                                                    "volley_phase",
                                                    Codec.intRange(0, 16),
                                                    DEFAULT.volleyPhase)
                                            .forGetter(LightningSettings::volleyPhase),
                                    number(
                                                    "volley_pause_seconds",
                                                    0,
                                                    600,
                                                    DEFAULT.volleyPauseSeconds)
                                            .forGetter(LightningSettings::volleyPauseSeconds),
                                    number("gap_seconds", 0, 10, DEFAULT.gapSeconds)
                                            .forGetter(LightningSettings::gapSeconds),
                                    number("lead", 0, 3, DEFAULT.lead)
                                            .forGetter(LightningSettings::lead))
                            .apply(i, LightningSettings::new));

    private static com.mojang.serialization.MapCodec<Double> number(
            String name, double min, double max, double usual) {
        return Settings.setting(name, Codec.doubleRange(min, max), usual);
    }
}
