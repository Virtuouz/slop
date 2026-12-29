package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.core.api.config.SyncedSettings;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * What players' games need of the server's settings to show a mob.
 *
 * @param rarePercent how many have the rare body of their kind
 */
public record LookSettings(double rarePercent) implements CustomPacketPayload {
    private static final CustomPacketPayload.Type<LookSettings> TYPE =
            new CustomPacketPayload.Type<>(SlopOccupations.id("looks"));

    private static final StreamCodec<RegistryFriendlyByteBuf, LookSettings> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.DOUBLE, LookSettings::rarePercent, LookSettings::new);

    private static SyncedSettings<LookSettings> synced;

    static LookSettings own() {
        return new LookSettings(SlopOccupations.CONFIG.get().sewnFacePercent());
    }

    /** The server's settings, or this game's own while it has none. */
    public static LookSettings shown() {
        return synced.shown();
    }

    /** For the player's game, which receives them. */
    public static SyncedSettings<LookSettings> synced() {
        return synced;
    }

    public static void register() {
        synced =
                SyncedSettings.register(
                        TYPE,
                        CODEC,
                        LookSettings::own,
                        Perf.part(SlopOccupations.MOD_ID, "settings sync"));
    }

    /** Whether this mob is one of the few. It follows from its ID, so everybody sees the same. */
    public boolean rare(UUID mob) {
        // Mixed, as some bits of an ID are the same for all.
        long bits = mob.getMostSignificantBits() * 31 + mob.getLeastSignificantBits();
        bits = (bits ^ bits >>> 32) * 0x9E3779B97F4A7C15L;
        return (bits >>> 11) * 0x1.0p-53 * 100 < rarePercent;
    }

    @Override
    public CustomPacketPayload.Type<LookSettings> type() {
        return TYPE;
    }
}
