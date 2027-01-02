package io.github.virtuouz.slop.magic.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.SlopMagic;

/**
 * Each player's own choices, in {@code config/slop_magic_client.json}.
 *
 * @param sigilSize the sigil's width, as a part of the window's height or width, whichever is less
 * @param penSpeed multiplies how far the mouse moves the pen
 * @param settleSeconds how long after the key the pen stays where it is, while the hand comes to
 *     rest from aiming
 * @param cameraReturnSeconds how long the view takes to follow the mouse fully again, so that the
 *     end of the last stroke doesn't tear it away
 */
public record ClientSettings(
        double sigilSize,
        double penSpeed,
        double settleSeconds,
        double cameraReturnSeconds,
        double darkening,
        double flashAndJolt,
        boolean cameraJolt,
        boolean reducedEffects) {
    private static final ClientSettings DEFAULT =
            new ClientSettings(0.4, 1, 0.05, 0.2, 70, 60, true, false);

    private static final Codec<ClientSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    setting("sigil_size", 0.1, 1, DEFAULT.sigilSize)
                                            .forGetter(ClientSettings::sigilSize),
                                    setting("pen_speed", 0.1, 10, DEFAULT.penSpeed)
                                            .forGetter(ClientSettings::penSpeed),
                                    setting("settle_seconds", 0, 1, DEFAULT.settleSeconds)
                                            .forGetter(ClientSettings::settleSeconds),
                                    setting(
                                                    "camera_return_seconds",
                                                    0,
                                                    2,
                                                    DEFAULT.cameraReturnSeconds)
                                            .forGetter(ClientSettings::cameraReturnSeconds),
                                    setting("darkening", 0, 100, DEFAULT.darkening)
                                            .forGetter(ClientSettings::darkening),
                                    setting("flash_and_jolt", 0, 100, DEFAULT.flashAndJolt)
                                            .forGetter(ClientSettings::flashAndJolt),
                                    Settings.setting("camera_jolt", Codec.BOOL, true)
                                            .forGetter(ClientSettings::cameraJolt),
                                    Settings.setting("reduced_effects", Codec.BOOL, false)
                                            .forGetter(ClientSettings::reducedEffects))
                            .apply(i, ClientSettings::new));

    private static ConfigFile<ClientSettings> file;

    static void load() {
        file = ConfigFile.register(SlopMagic.MOD_ID + "_client", CODEC, DEFAULT);
    }

    static ClientSettings get() {
        return file == null ? DEFAULT : file.get();
    }

    private static MapCodec<Double> setting(String name, double min, double max, double value) {
        return Settings.setting(name, DataCodecs.number(name, min, max), value);
    }
}
