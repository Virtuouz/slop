package io.github.virtuouz.slop.metals.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.metals.SlopMetals;

/**
 * Each player's own choices, in {@code config/slop_metals_client.json}.
 *
 * @param hammerByItself metal on an anvil is shaped without a click, in the time that it takes to
 *     strike every beat
 */
public record ClientSettings(boolean hammerByItself) {
    private static final ClientSettings DEFAULT = new ClientSettings(false);

    private static final Codec<ClientSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "hammer_by_itself",
                                                    Codec.BOOL,
                                                    DEFAULT.hammerByItself)
                                            .forGetter(ClientSettings::hammerByItself))
                            .apply(i, ClientSettings::new));

    private static final ConfigFile<ClientSettings> FILE =
            ConfigFile.register(SlopMetals.MOD_ID + "_client", CODEC, DEFAULT);

    static void load() {
        // Reading the class is enough.
    }

    static ClientSettings get() {
        return FILE.get();
    }
}
