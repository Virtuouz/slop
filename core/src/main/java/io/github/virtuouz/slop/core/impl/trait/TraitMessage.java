package io.github.virtuouz.slop.core.impl.trait;

import io.github.virtuouz.slop.core.SlopCore;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** What a player's traits have built up, for everybody who sees that player. */
public record TraitMessage(int entity, List<Shown> traits) implements CustomPacketPayload {
    public static final int MOST = 8;

    /** Nothing happened, it was lost, or it was released. */
    public enum Event {
        NONE,
        LOST,
        RELEASED
    }

    /**
     * One trait.
     *
     * @param weapon on the weapon, not on the armor
     * @param stored a part of the blows is kept in it, unlike a streak
     * @param level from 0 to {@link #MOST}
     */
    public record Shown(int color, boolean weapon, boolean stored, int level, Event event) {
        private static final StreamCodec<ByteBuf, Shown> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.INT,
                        Shown::color,
                        ByteBufCodecs.BOOL,
                        Shown::weapon,
                        ByteBufCodecs.BOOL,
                        Shown::stored,
                        ByteBufCodecs.VAR_INT,
                        Shown::level,
                        ByteBufCodecs.idMapper(
                                i -> Event.values()[Math.clamp(i, 0, 2)], Event::ordinal),
                        Shown::event,
                        Shown::new);

        Shown calm() {
            return event == Event.NONE ? this : new Shown(color, weapon, stored, level, Event.NONE);
        }
    }

    public static final CustomPacketPayload.Type<TraitMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "traits"));
    static final StreamCodec<ByteBuf, TraitMessage> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    TraitMessage::entity,
                    Shown.CODEC.apply(ByteBufCodecs.list(16)),
                    TraitMessage::traits,
                    TraitMessage::new);

    @Override
    public CustomPacketPayload.Type<TraitMessage> type() {
        return TYPE;
    }
}
