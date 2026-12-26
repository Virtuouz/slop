package io.github.virtuouz.slop.titles.impl.net;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.titles.impl.data.Card;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * A card from the server.
 *
 * @param kind of trigger, which players may have turned off
 * @param subject what it is about
 * @param first the card for the first time, which only the player's game can tell
 * @param againAfterSeconds how long the same stays silent
 */
public record ShowMessage(
        ResourceLocation kind,
        ResourceLocation subject,
        Optional<Card> first,
        Card card,
        double againAfterSeconds)
        implements CustomPacketPayload {
    public static final Type<ShowMessage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("slop_titles", "show"));

    private static final Codec<ShowMessage> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ResourceLocation.CODEC
                                            .fieldOf("kind")
                                            .forGetter(ShowMessage::kind),
                                    ResourceLocation.CODEC
                                            .fieldOf("subject")
                                            .forGetter(ShowMessage::subject),
                                    Card.CODEC
                                            .optionalFieldOf("first")
                                            .forGetter(ShowMessage::first),
                                    Card.CODEC.fieldOf("card").forGetter(ShowMessage::card),
                                    Codec.DOUBLE
                                            .fieldOf("again")
                                            .forGetter(ShowMessage::againAfterSeconds))
                            .apply(i, ShowMessage::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShowMessage> STREAM_CODEC =
            ByteBufCodecs.fromCodecWithRegistries(CODEC);

    @Override
    public Type<ShowMessage> type() {
        return TYPE;
    }
}
