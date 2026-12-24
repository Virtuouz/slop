package io.github.virtuouz.slop.bosses.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * Each player's own choices, in {@code config/slop_bosses_client.json}.
 *
 * @param cameraShake the view shakes with what bosses do close by
 */
public record ClientSettings(boolean cameraShake) {
    private static final ClientSettings DEFAULT = new ClientSettings(true);

    private static final Codec<ClientSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "camera_shake", Codec.BOOL, DEFAULT.cameraShake)
                                            .forGetter(ClientSettings::cameraShake))
                            .apply(i, ClientSettings::new));

    private static ConfigFile<ClientSettings> file;

    static void load() {
        file = ConfigFile.register(SlopBosses.MOD_ID + "_client", CODEC, DEFAULT);
    }

    public static ClientSettings get() {
        return file == null ? DEFAULT : file.get();
    }
}
