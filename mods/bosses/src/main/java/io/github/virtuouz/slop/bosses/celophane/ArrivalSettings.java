package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * {@code config/slop_bosses_arrival.json}.
 *
 * @param celophane whether she comes when the first dragon of a world has died
 * @param pauseDays how long she can't be called after she was defeated, in days of the game
 */
record ArrivalSettings(boolean celophane, double pauseDays) {
    private static final int DAY = 24000;
    private static final ArrivalSettings DEFAULT = new ArrivalSettings(true, 1);

    private static final Codec<ArrivalSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "celophane_after_first_dragon",
                                                    Codec.BOOL,
                                                    DEFAULT.celophane)
                                            .forGetter(ArrivalSettings::celophane),
                                    Settings.setting(
                                                    "celophane_pause_days",
                                                    Codec.doubleRange(0, 1000),
                                                    DEFAULT.pauseDays)
                                            .forGetter(ArrivalSettings::pauseDays))
                            .apply(i, ArrivalSettings::new));

    private static ConfigFile<ArrivalSettings> file;

    static void register() {
        file = ConfigFile.register("slop_bosses_arrival", CODEC, DEFAULT);
    }

    static boolean arrives() {
        return file.get().celophane;
    }

    static long pauseTicks() {
        return Math.round(file.get().pauseDays * DAY);
    }
}
