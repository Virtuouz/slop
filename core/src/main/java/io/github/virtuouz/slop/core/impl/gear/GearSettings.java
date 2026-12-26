package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.config.SyncedSettings;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The core's settings about gear that a player's game needs to show which gems sleep.
 *
 * @param armorGems the most gems at work on everything a player wears
 */
public record GearSettings(int armorGems) implements CustomPacketPayload {
    private static final CustomPacketPayload.Type<GearSettings> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "gear_settings"));
    private static final StreamCodec<ByteBuf, GearSettings> CODEC =
            ByteBufCodecs.VAR_INT.map(GearSettings::new, GearSettings::armorGems);

    private static SyncedSettings<GearSettings> synced;

    /** For the player's game, which receives them. Empty without a gear mod. */
    public static Optional<SyncedSettings<GearSettings>> synced() {
        return Optional.ofNullable(synced);
    }

    /** The server's settings, or this game's own while it has none. */
    static GearSettings shown() {
        return synced == null ? own() : synced.shown();
    }

    private static GearSettings own() {
        return new GearSettings(SlopCore.CONFIG.get().armorGems());
    }

    static void register() {
        synced =
                SyncedSettings.register(
                        TYPE,
                        CODEC,
                        GearSettings::own,
                        Perf.part(SlopCore.MOD_ID, "gear settings"));
    }

    @Override
    public CustomPacketPayload.Type<GearSettings> type() {
        return TYPE;
    }
}
