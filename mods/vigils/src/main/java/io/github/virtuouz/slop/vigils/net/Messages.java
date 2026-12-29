package io.github.virtuouz.slop.vigils.net;

import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.fire.Fire;
import io.github.virtuouz.slop.vigils.fire.Visits;
import io.github.virtuouz.slop.vigils.journey.JourneyMessage;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** What the server and players' games say to each other. Nothing a game says is taken as true. */
public final class Messages {
    /** Whether one can travel to a fire of the list now, and why not. */
    public enum State {
        READY,
        OUT,
        PRIVATE,
        /** Taken away. */
        GONE
    }

    /** A line of the list. */
    public record Entry(
            UUID id, String name, String ownerName, GlobalPos at, State state, boolean mine) {
        static final StreamCodec<FriendlyByteBuf, Entry> CODEC =
                StreamCodec.of(
                        (out, entry) -> {
                            out.writeUUID(entry.id);
                            out.writeUtf(entry.name);
                            out.writeUtf(entry.ownerName);
                            out.writeGlobalPos(entry.at);
                            out.writeEnum(entry.state);
                            out.writeBoolean(entry.mine);
                        },
                        in ->
                                new Entry(
                                        in.readUUID(),
                                        in.readUtf(),
                                        in.readUtf(),
                                        in.readGlobalPos(),
                                        in.readEnum(State.class),
                                        in.readBoolean()));
    }

    /**
     * What a player sees at a fire.
     *
     * @param opens whether the window opens; else only one that is open shows it
     * @param here the fire itself
     * @param open whether it is public
     * @param guests how many others may use it while it is private, or {@link #NO_GUESTS} for
     *     whoever has no say in it
     * @param restTicks how long the player still has to rest
     */
    public record FireList(
            boolean opens, Entry here, boolean open, int guests, int restTicks, List<Entry> others)
            implements CustomPacketPayload {
        public static final int NO_GUESTS = -1;
        public static final Type<FireList> TYPE = new Type<>(SlopVigils.id("fires"));
        static final StreamCodec<FriendlyByteBuf, FireList> CODEC =
                StreamCodec.of(
                        (out, list) -> {
                            out.writeBoolean(list.opens);
                            Entry.CODEC.encode(out, list.here);
                            out.writeBoolean(list.open);
                            out.writeInt(list.guests);
                            out.writeVarInt(list.restTicks);
                            out.writeCollection(
                                    list.others, (to, entry) -> Entry.CODEC.encode(out, entry));
                        },
                        in ->
                                new FireList(
                                        in.readBoolean(),
                                        Entry.CODEC.decode(in),
                                        in.readBoolean(),
                                        in.readInt(),
                                        in.readVarInt(),
                                        in.readList(from -> Entry.CODEC.decode(in))));

        @Override
        public Type<FireList> type() {
            return TYPE;
        }
    }

    /** A sentence for the player: in the open window, or above the hotbar. */
    public record Told(Component what) implements CustomPacketPayload {
        public static final Type<Told> TYPE = new Type<>(SlopVigils.id("told"));
        static final StreamCodec<RegistryFriendlyByteBuf, Told> CODEC =
                ComponentSerialization.STREAM_CODEC.map(Told::new, Told::what);

        @Override
        public Type<Told> type() {
            return TYPE;
        }
    }

    /** The player wants to travel from the fire they are at to another. */
    public record Travel(UUID from, UUID to) implements CustomPacketPayload {
        public static final Type<Travel> TYPE = new Type<>(SlopVigils.id("travel"));
        static final StreamCodec<ByteBuf, Travel> CODEC =
                StreamCodec.composite(
                        UUIDUtil.STREAM_CODEC,
                        Travel::from,
                        UUIDUtil.STREAM_CODEC,
                        Travel::to,
                        Travel::new);

        @Override
        public Type<Travel> type() {
            return TYPE;
        }
    }

    /** The owner calls their fire something else, or opens or closes it. */
    public record Change(UUID fire, String name, boolean open) implements CustomPacketPayload {
        public static final Type<Change> TYPE = new Type<>(SlopVigils.id("change"));
        static final StreamCodec<ByteBuf, Change> CODEC =
                StreamCodec.composite(
                        UUIDUtil.STREAM_CODEC,
                        Change::fire,
                        ByteBufCodecs.stringUtf8(Fire.LONGEST_NAME),
                        Change::name,
                        ByteBufCodecs.BOOL,
                        Change::open,
                        Change::new);

        @Override
        public Type<Change> type() {
            return TYPE;
        }
    }

    /** The player strikes a fire from their list. */
    public record Forget(UUID at, UUID fire) implements CustomPacketPayload {
        public static final Type<Forget> TYPE = new Type<>(SlopVigils.id("forget"));
        static final StreamCodec<ByteBuf, Forget> CODEC =
                StreamCodec.composite(
                        UUIDUtil.STREAM_CODEC,
                        Forget::at,
                        UUIDUtil.STREAM_CODEC,
                        Forget::fire,
                        Forget::new);

        @Override
        public Type<Forget> type() {
            return TYPE;
        }
    }

    /** The owner takes back every invitation to their fire. */
    public record SendGuestsAway(UUID fire) implements CustomPacketPayload {
        public static final Type<SendGuestsAway> TYPE =
                new Type<>(SlopVigils.id("send_guests_away"));
        static final StreamCodec<ByteBuf, SendGuestsAway> CODEC =
                UUIDUtil.STREAM_CODEC.map(SendGuestsAway::new, SendGuestsAway::fire);

        @Override
        public Type<SendGuestsAway> type() {
            return TYPE;
        }
    }

    private Messages() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(JourneyMessage.TYPE, JourneyMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(FireList.TYPE, FireList.CODEC);
        PayloadTypeRegistry.playS2C().register(Told.TYPE, Told.CODEC);
        PayloadTypeRegistry.playC2S().register(Travel.TYPE, Travel.CODEC);
        PayloadTypeRegistry.playC2S().register(Change.TYPE, Change.CODEC);
        PayloadTypeRegistry.playC2S().register(Forget.TYPE, Forget.CODEC);
        PayloadTypeRegistry.playC2S().register(SendGuestsAway.TYPE, SendGuestsAway.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(
                SendGuestsAway.TYPE,
                (message, context) -> Visits.sendGuestsAway(context.player(), message.fire()));
        ServerPlayNetworking.registerGlobalReceiver(
                Travel.TYPE,
                (message, context) ->
                        Visits.travel(context.player(), message.from(), message.to()));
        ServerPlayNetworking.registerGlobalReceiver(
                Change.TYPE,
                (message, context) ->
                        Visits.change(
                                context.player(), message.fire(), message.name(), message.open()));
        ServerPlayNetworking.registerGlobalReceiver(
                Forget.TYPE,
                (message, context) ->
                        Visits.forget(context.player(), message.at(), message.fire()));
    }

    public static void send(ServerPlayer to, CustomPacketPayload message) {
        if (to.connection != null && ServerPlayNetworking.canSend(to, message.type())) {
            ServerPlayNetworking.send(to, message);
        }
    }

    public static void tell(ServerPlayer to, Component what) {
        if (to.connection == null) {
            return;
        }
        if (ServerPlayNetworking.canSend(to, Told.TYPE)) {
            ServerPlayNetworking.send(to, new Told(what));
        } else {
            to.displayClientMessage(what, true);
        }
    }
}
