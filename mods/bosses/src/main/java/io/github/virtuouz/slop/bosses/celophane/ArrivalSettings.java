package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;

/** {@code config/slop_bosses_arrival.json}. */
record ArrivalSettings(boolean celophane) {
    private static final ArrivalSettings DEFAULT = new ArrivalSettings(true);

    private static final Codec<ArrivalSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "celophane_after_first_dragon",
                                                    Codec.BOOL,
                                                    DEFAULT.celophane)
                                            .forGetter(ArrivalSettings::celophane))
                            .apply(i, ArrivalSettings::new));

    private static ConfigFile<ArrivalSettings> file;

    static void register() {
        file = ConfigFile.register("slop_bosses_arrival", CODEC, DEFAULT);
    }

    static boolean arrives() {
        return file.get().celophane;
    }
}
