package io.github.virtuouz.slop.combat.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * Each player's own choices, in {@code config/slop_combat_client.json}.
 *
 * @param drawnAnimations players move with their weapons as drawn. Otherwise by the simpler poses
 *     worked out from an attack's numbers
 */
public record ClientSettings(boolean drawnAnimations) {
    private static final ClientSettings DEFAULT = new ClientSettings(true);

    private static final Codec<ClientSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "drawn_animations",
                                                    Codec.BOOL,
                                                    DEFAULT.drawnAnimations)
                                            .forGetter(ClientSettings::drawnAnimations))
                            .apply(i, ClientSettings::new));

    private static ConfigFile<ClientSettings> file;

    static void load() {
        file = ConfigFile.register(SlopCombat.MOD_ID + "_client", CODEC, DEFAULT);
    }

    public static ClientSettings get() {
        return file == null ? DEFAULT : file.get();
    }
}
