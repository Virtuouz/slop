package io.github.virtuouz.slop.metals.impl;

import io.github.virtuouz.slop.core.api.config.SyncedSettings;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.metals.SlopMetals;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What a player's game needs of the server, so that it shows no cracks where none can be. */
public record MetalsSettings(MetalsConfig config) implements CustomPacketPayload {
    private static final CustomPacketPayload.Type<MetalsSettings> TYPE =
            new CustomPacketPayload.Type<>(SlopMetals.id("settings"));

    private static SyncedSettings<MetalsSettings> synced;

    /** For the player's game, which receives them. */
    public static SyncedSettings<MetalsSettings> synced() {
        return synced;
    }

    /** By the server's settings, or this game's own while it has none. */
    static boolean gates() {
        return synced.shown().config.pickaxeGates();
    }

    /** What this server goes by. */
    public static MetalsConfig server() {
        return SlopMetals.CONFIG.get();
    }

    public static void register() {
        synced =
                SyncedSettings.register(
                        TYPE,
                        ByteBufCodecs.fromCodec(MetalsConfig.CODEC)
                                .map(MetalsSettings::new, MetalsSettings::config)
                                .cast(),
                        () -> new MetalsSettings(SlopMetals.CONFIG.get()),
                        Perf.part(SlopMetals.MOD_ID, "settings sync"));
    }

    @Override
    public CustomPacketPayload.Type<MetalsSettings> type() {
        return TYPE;
    }
}
