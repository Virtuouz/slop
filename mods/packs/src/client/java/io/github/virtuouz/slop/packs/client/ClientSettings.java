package io.github.virtuouz.slop.packs.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.packs.SlopPacks;
import io.github.virtuouz.slop.packs.impl.PackLook;

/**
 * Each player's own choices, in {@code config/slop_packs_client.json}.
 *
 * @param look how everybody sees the pack of this player
 * @param detailBlocks farther away only the large parts of a pack are drawn
 */
public record ClientSettings(PackLook look, int detailBlocks) {
    private static final ClientSettings DEFAULT = new ClientSettings(PackLook.FULL, 24);

    private static final Codec<ClientSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("look", PackLook.CODEC, DEFAULT.look)
                                            .forGetter(ClientSettings::look),
                                    Settings.setting(
                                                    "detail_blocks",
                                                    Codec.intRange(0, 256),
                                                    DEFAULT.detailBlocks)
                                            .forGetter(ClientSettings::detailBlocks))
                            .apply(i, ClientSettings::new));

    private static ConfigFile<ClientSettings> file;

    static void load() {
        file = ConfigFile.register(SlopPacks.MOD_ID + "_client", CODEC, DEFAULT);
    }

    static ClientSettings get() {
        return file == null ? DEFAULT : file.get();
    }

    static void choose(PackLook look) {
        file.save(new ClientSettings(look, get().detailBlocks));
        SlopPacksClient.tellLook();
    }
}
