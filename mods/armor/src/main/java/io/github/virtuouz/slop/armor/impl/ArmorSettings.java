package io.github.virtuouz.slop.armor.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.config.SyncedSettings;
import io.github.virtuouz.slop.core.api.perf.Perf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * What a player's game needs of the server for the tooltip and the anvil.
 *
 * @param engine whether the server has the combat engine
 */
public record ArmorSettings(ArmorConfig config, boolean engine) implements CustomPacketPayload {
    private static final CustomPacketPayload.Type<ArmorSettings> TYPE =
            new CustomPacketPayload.Type<>(SlopArmor.id("settings"));

    private static final Codec<ArmorSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ArmorConfig.CODEC
                                            .fieldOf("config")
                                            .forGetter(ArmorSettings::config),
                                    Codec.BOOL.fieldOf("engine").forGetter(ArmorSettings::engine))
                            .apply(i, ArmorSettings::new));

    private static SyncedSettings<ArmorSettings> synced;

    /** What this game has itself. */
    static ArmorSettings own() {
        return new ArmorSettings(ArmorConfig.file().get(), CombatSignals.isActive());
    }

    /** The server's settings, or this game's own while it has none. */
    public static ArmorSettings shown() {
        return synced.shown();
    }

    /** For the player's game, which receives them. */
    public static SyncedSettings<ArmorSettings> synced() {
        return synced;
    }

    static void register() {
        synced =
                SyncedSettings.register(
                        TYPE,
                        ByteBufCodecs.fromCodec(CODEC),
                        ArmorSettings::own,
                        Perf.part(SlopArmor.MOD_ID, "settings sync"));
    }

    @Override
    public CustomPacketPayload.Type<ArmorSettings> type() {
        return TYPE;
    }
}
