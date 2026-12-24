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
 * @param viewTurning the view turns along while a force field swirls the player around
 */
public record ClientSettings(boolean cameraShake, boolean viewTurning) {
    private static final ClientSettings DEFAULT = new ClientSettings(true, true);

    private static final Codec<ClientSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "camera_shake", Codec.BOOL, DEFAULT.cameraShake)
                                            .forGetter(ClientSettings::cameraShake),
                                    Settings.setting(
                                                    "view_turning", Codec.BOOL, DEFAULT.viewTurning)
                                            .forGetter(ClientSettings::viewTurning))
                            .apply(i, ClientSettings::new));

    private static ConfigFile<ClientSettings> file;

    static void load() {
        file = ConfigFile.register(SlopBosses.MOD_ID + "_client", CODEC, DEFAULT);
    }

    public static ClientSettings get() {
        return file == null ? DEFAULT : file.get();
    }
}
