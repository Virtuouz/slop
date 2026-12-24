package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * One mob's stagger bar, as a player is to see it. Sent when that changes.
 *
 * @param entity the mob's entity ID
 * @param bossBar the boss bar to draw it under, or empty for a mob without one
 * @param filled how much is filled, from 0 to {@link #STEPS}
 */
public record StaggerMessage(int entity, Optional<UUID> bossBar, int filled, State state)
        implements CustomPacketPayload {
    /** As wide as a boss bar, so that each step is one pixel. */
    public static final int STEPS = 182;

    public enum State {
        /** The mob's bar is to be taken away. */
        GONE,
        FILLING,
        /** It can't be filled now. */
        LOCKED,
        /** Full, or running out while the mob is stopped. */
        FULL
    }

    public static StaggerMessage gone(int entity) {
        return new StaggerMessage(entity, Optional.empty(), 0, State.GONE);
    }

    public static final CustomPacketPayload.Type<StaggerMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "stagger"));

    static final StreamCodec<FriendlyByteBuf, StaggerMessage> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    StaggerMessage::entity,
                    ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC),
                    StaggerMessage::bossBar,
                    ByteBufCodecs.VAR_INT,
                    StaggerMessage::filled,
                    ByteBufCodecs.idMapper(id -> State.values()[id], State::ordinal),
                    StaggerMessage::state,
                    StaggerMessage::new);

    @Override
    public CustomPacketPayload.Type<StaggerMessage> type() {
        return TYPE;
    }
}
