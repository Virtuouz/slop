package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.SlopGraves;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/** Dealing with Sorrow, for games with the mod. They ask, and the server decides. */
public final class DealMessages {
    // A message may have a megabyte.
    private static final int ROOM = 500_000;

    /**
     * A saved grave of the player who is told of it.
     *
     * @param price in emeralds, 0 if it is paid for
     * @param paid whether only the rest of it is left to fetch
     */
    public record Offer(
            UUID grave,
            Component cause,
            Component where,
            int minutesAgo,
            int price,
            boolean paid,
            int xp) {
        static final StreamCodec<RegistryFriendlyByteBuf, Offer> CODEC =
                StreamCodec.of(
                        (out, offer) -> {
                            out.writeUUID(offer.grave);
                            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(out, offer.cause);
                            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(out, offer.where);
                            out.writeVarInt(offer.minutesAgo);
                            out.writeVarInt(offer.price);
                            out.writeBoolean(offer.paid);
                            out.writeVarInt(offer.xp);
                        },
                        in ->
                                new Offer(
                                        in.readUUID(),
                                        ComponentSerialization.TRUSTED_STREAM_CODEC.decode(in),
                                        ComponentSerialization.TRUSTED_STREAM_CODEC.decode(in),
                                        in.readVarInt(),
                                        in.readVarInt(),
                                        in.readBoolean(),
                                        in.readVarInt()));
    }

    /**
     * What Sorrow has for this player. Opens the screen, or brings it up to date.
     *
     * @param sorrow its entity, or {@link #NOBODY} if it doesn't deal with them any more
     * @param more how many further graves there are that aren't listed
     * @param says what came of the last thing they asked for, or empty
     */
    public record Deal(int sorrow, List<Offer> offers, int more, Component says)
            implements CustomPacketPayload {
        public static final int NOBODY = -1;
        public static final Type<Deal> TYPE = new Type<>(SlopGraves.id("deal"));
        static final StreamCodec<RegistryFriendlyByteBuf, Deal> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT,
                        Deal::sorrow,
                        Offer.CODEC.apply(ByteBufCodecs.list()),
                        Deal::offers,
                        ByteBufCodecs.VAR_INT,
                        Deal::more,
                        ComponentSerialization.TRUSTED_STREAM_CODEC,
                        Deal::says,
                        Deal::new);

        @Override
        public Type<Deal> type() {
            return TYPE;
        }
    }

    /**
     * What is in one of these graves.
     *
     * @param more how many further stacks there are that would make the message too long
     */
    public record Goods(UUID grave, List<ItemStack> stacks, int more)
            implements CustomPacketPayload {
        public static final Type<Goods> TYPE = new Type<>(SlopGraves.id("goods"));
        static final StreamCodec<RegistryFriendlyByteBuf, Goods> CODEC =
                StreamCodec.composite(
                        UUIDUtil.STREAM_CODEC,
                        Goods::grave,
                        ItemStack.LIST_STREAM_CODEC,
                        Goods::stacks,
                        ByteBufCodecs.VAR_INT,
                        Goods::more,
                        Goods::new);

        @Override
        public Type<Goods> type() {
            return TYPE;
        }
    }

    /** The player wants to see what is in a grave. */
    public record Look(UUID grave) implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(SlopGraves.id("look"));
        static final StreamCodec<ByteBuf, Look> CODEC =
                UUIDUtil.STREAM_CODEC.map(Look::new, Look::grave);

        @Override
        public Type<Look> type() {
            return TYPE;
        }
    }

    /**
     * The player wants a grave back.
     *
     * @param price what their game showed. They never pay another
     */
    public record Buy(UUID grave, int price) implements CustomPacketPayload {
        public static final Type<Buy> TYPE = new Type<>(SlopGraves.id("buy"));
        static final StreamCodec<ByteBuf, Buy> CODEC =
                StreamCodec.composite(
                        UUIDUtil.STREAM_CODEC,
                        Buy::grave,
                        ByteBufCodecs.VAR_INT,
                        Buy::price,
                        Buy::new);

        @Override
        public Type<Buy> type() {
            return TYPE;
        }
    }

    /** They have closed the screen. */
    public record Done() implements CustomPacketPayload {
        public static final Type<Done> TYPE = new Type<>(SlopGraves.id("done"));
        static final StreamCodec<ByteBuf, Done> CODEC = StreamCodec.unit(new Done());

        @Override
        public Type<Done> type() {
            return TYPE;
        }
    }

    private DealMessages() {}

    static void register() {
        PayloadTypeRegistry.playS2C().register(Deal.TYPE, Deal.CODEC);
        PayloadTypeRegistry.playS2C().register(Goods.TYPE, Goods.CODEC);
        PayloadTypeRegistry.playC2S().register(Look.TYPE, Look.CODEC);
        PayloadTypeRegistry.playC2S().register(Buy.TYPE, Buy.CODEC);
        PayloadTypeRegistry.playC2S().register(Done.TYPE, Done.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(
                Look.TYPE, (look, context) -> Deals.look(context.player(), look.grave()));
        ServerPlayNetworking.registerGlobalReceiver(
                Buy.TYPE, (buy, context) -> Deals.buy(context.player(), buy.grave(), buy.price()));
        ServerPlayNetworking.registerGlobalReceiver(
                Done.TYPE, (done, context) -> Deals.end(context.player()));
    }

    /** The first ones that a message has room for. */
    static <T> List<T> fitting(
            List<T> all,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            RegistryAccess registries) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        List<T> fitting = new ArrayList<>();
        try {
            for (T one : all) {
                codec.encode(buffer, one);
                if (buffer.writerIndex() > ROOM) {
                    break;
                }
                fitting.add(one);
            }
        } finally {
            buffer.release();
        }
        return fitting;
    }
}
