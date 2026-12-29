package io.github.virtuouz.slop.vigils.obol;

import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.fire.Visits;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What the server and players' games say to each other about coins. */
public final class ObolMessages {
    /** How another player stands to the one who reads the list. */
    public enum State {
        /** They have to be asked. */
        ASK,
        COMPANION,
        /** A companion who isn't there. */
        AWAY,
        /** Asked just now. */
        ASKED,
        /** Said no or nothing a short time ago. */
        LATER,
        /** Doesn't want to be asked. */
        CLOSED
    }

    /** A line of the list. */
    public record Other(UUID id, String name, State state) {}

    /**
     * Whom the player can reach.
     *
     * @param opens whether the window opens; else only one that is open shows it
     * @param askable whether the player may be asked by others
     * @param restTicks how long they still have to rest
     */
    public record Everybody(boolean opens, boolean askable, int restTicks, List<Other> others)
            implements CustomPacketPayload {
        public static final Type<Everybody> TYPE = new Type<>(SlopVigils.id("everybody"));
        static final StreamCodec<FriendlyByteBuf, Everybody> CODEC =
                StreamCodec.of(
                        (out, all) -> {
                            out.writeBoolean(all.opens);
                            out.writeBoolean(all.askable);
                            out.writeVarInt(all.restTicks);
                            out.writeCollection(
                                    all.others,
                                    (to, other) -> {
                                        to.writeUUID(other.id);
                                        to.writeUtf(other.name);
                                        to.writeEnum(other.state);
                                    });
                        },
                        in ->
                                new Everybody(
                                        in.readBoolean(),
                                        in.readBoolean(),
                                        in.readVarInt(),
                                        in.readList(from ->
                                                new Other(
                                                        from.readUUID(),
                                                        from.readUtf(),
                                                        from.readEnum(State.class)))));

        @Override
        public Type<Everybody> type() {
            return TYPE;
        }
    }

    public enum Card {
        /** Somebody wants to come and waits for an answer. */
        ASKS,
        /** Somebody is on the way, and can still be sent back. */
        COMES,
        /** Neither any more. */
        GONE
    }

    /** What the visited player sees at the edge of the screen. */
    public record Visitor(UUID who, String name, Card card, int ticks)
            implements CustomPacketPayload {
        public static final Type<Visitor> TYPE = new Type<>(SlopVigils.id("visitor"));
        static final StreamCodec<FriendlyByteBuf, Visitor> CODEC =
                StreamCodec.of(
                        (out, visitor) -> {
                            out.writeUUID(visitor.who);
                            out.writeUtf(visitor.name);
                            out.writeEnum(visitor.card);
                            out.writeVarInt(visitor.ticks);
                        },
                        in ->
                                new Visitor(
                                        in.readUUID(),
                                        in.readUtf(),
                                        in.readEnum(Card.class),
                                        in.readVarInt()));

        @Override
        public Type<Visitor> type() {
            return TYPE;
        }
    }

    /** The player wants to go to somebody. */
    public record Ask(UUID whom) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(SlopVigils.id("ask"));
        static final StreamCodec<ByteBuf, Ask> CODEC =
                UUIDUtil.STREAM_CODEC.map(Ask::new, Ask::whom);

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    /** The player lets the one in who asked, or not. */
    public record Answer(UUID who, boolean yes) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = new Type<>(SlopVigils.id("answer"));
        static final StreamCodec<ByteBuf, Answer> CODEC =
                StreamCodec.composite(
                        UUIDUtil.STREAM_CODEC,
                        Answer::who,
                        ByteBufCodecs.BOOL,
                        Answer::yes,
                        Answer::new);

        @Override
        public Type<Answer> type() {
            return TYPE;
        }
    }

    /** The player is nobody's companion any more. */
    public record Part(UUID from) implements CustomPacketPayload {
        public static final Type<Part> TYPE = new Type<>(SlopVigils.id("part"));
        static final StreamCodec<ByteBuf, Part> CODEC =
                UUIDUtil.STREAM_CODEC.map(Part::new, Part::from);

        @Override
        public Type<Part> type() {
            return TYPE;
        }
    }

    /** Whether others may ask the player. */
    public record Askable(boolean on) implements CustomPacketPayload {
        public static final Type<Askable> TYPE = new Type<>(SlopVigils.id("askable"));
        static final StreamCodec<ByteBuf, Askable> CODEC =
                ByteBufCodecs.BOOL.map(Askable::new, Askable::on);

        @Override
        public Type<Askable> type() {
            return TYPE;
        }
    }

    /** The open window wants to know what has changed. */
    public record Look() implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(SlopVigils.id("look"));
        static final StreamCodec<ByteBuf, Look> CODEC = StreamCodec.unit(new Look());

        @Override
        public Type<Look> type() {
            return TYPE;
        }
    }

    private ObolMessages() {}

    static void register() {
        PayloadTypeRegistry.playS2C().register(Everybody.TYPE, Everybody.CODEC);
        PayloadTypeRegistry.playS2C().register(Visitor.TYPE, Visitor.CODEC);
        PayloadTypeRegistry.playC2S().register(Ask.TYPE, Ask.CODEC);
        PayloadTypeRegistry.playC2S().register(Answer.TYPE, Answer.CODEC);
        PayloadTypeRegistry.playC2S().register(Part.TYPE, Part.CODEC);
        PayloadTypeRegistry.playC2S().register(Askable.TYPE, Askable.CODEC);
        PayloadTypeRegistry.playC2S().register(Look.TYPE, Look.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(
                Ask.TYPE, (message, context) -> Asks.ask(context.player(), message.whom()));
        ServerPlayNetworking.registerGlobalReceiver(
                Answer.TYPE,
                (message, context) -> {
                    if (!Visits.tooFast(context.player())) {
                        Asks.answer(context.player(), message.who(), message.yes());
                    }
                });
        ServerPlayNetworking.registerGlobalReceiver(
                Part.TYPE, (message, context) -> Asks.part(context.player(), message.from()));
        ServerPlayNetworking.registerGlobalReceiver(
                Askable.TYPE,
                (message, context) -> {
                    if (!Visits.tooFast(context.player())) {
                        Asks.setAskable(context.player(), message.on());
                    }
                });
        ServerPlayNetworking.registerGlobalReceiver(
                Look.TYPE,
                (message, context) -> {
                    if (!Visits.tooFast(context.player())) {
                        Asks.look(context.player());
                    }
                });
    }
}
