package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.api.Grave;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Between the menu of deaths and the server. The game asks, and only names a grave. */
public final class MenuMessages {
    /** No more graves than this are sent at once, the newest. */
    public static final int MOST = 100;

    /** Asks for the list of one's own graves. */
    public record Ask() implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(SlopGraves.id("menu_ask"));
        static final StreamCodec<RegistryFriendlyByteBuf, Ask> CODEC = StreamCodec.unit(new Ask());

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    /** Asks for the compass of a grave again. */
    public record Again(UUID grave) implements CustomPacketPayload {
        public static final Type<Again> TYPE = new Type<>(SlopGraves.id("menu_compass"));
        static final StreamCodec<RegistryFriendlyByteBuf, Again> CODEC =
                StreamCodec.composite(UUIDUtil.STREAM_CODEC, Again::grave, Again::new);

        @Override
        public Type<Again> type() {
            return TYPE;
        }
    }

    /**
     * One grave, as far as its owner may know it: nothing of what it is worth.
     *
     * @param seconds left of played time
     */
    public record Entry(
            UUID grave,
            Component cause,
            ResourceKey<Level> level,
            BlockPos at,
            int seconds,
            Grave.State state) {
        static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC =
                StreamCodec.of(
                        (buf, entry) -> {
                            buf.writeUUID(entry.grave);
                            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, entry.cause);
                            buf.writeResourceKey(entry.level);
                            buf.writeBlockPos(entry.at);
                            buf.writeVarInt(entry.seconds);
                            buf.writeEnum(entry.state);
                        },
                        buf ->
                                new Entry(
                                        buf.readUUID(),
                                        ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf),
                                        buf.readResourceKey(Registries.DIMENSION),
                                        buf.readBlockPos(),
                                        buf.readVarInt(),
                                        buf.readEnum(Grave.State.class)));
    }

    /** What became of the last wish for a compass. */
    public enum Note {
        NONE,
        GIVEN,
        /** They get it once there is room for it. */
        WAITS,
        REFUSED
    }

    /**
     * @param entries the newest first
     * @param more older graves that are left out
     */
    public record Listing(List<Entry> entries, int more, Note note) implements CustomPacketPayload {
        public static final Type<Listing> TYPE = new Type<>(SlopGraves.id("menu_list"));
        static final StreamCodec<RegistryFriendlyByteBuf, Listing> CODEC =
                StreamCodec.composite(
                        Entry.CODEC.apply(ByteBufCodecs.list(MOST)),
                        Listing::entries,
                        ByteBufCodecs.VAR_INT,
                        Listing::more,
                        ByteBufCodecs.idMapper(i -> Note.values()[i], Note::ordinal),
                        Listing::note,
                        Listing::new);

        @Override
        public Type<Listing> type() {
            return TYPE;
        }
    }

    private MenuMessages() {}
}
