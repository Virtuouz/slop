package io.github.virtuouz.slop.armor.impl.trim;

import io.github.virtuouz.slop.armor.SlopArmor;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Tells a player's game what their own trims do. Sent to nobody else, and only on a change. */
public record TrimsMessage(List<Entry> trims) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<TrimsMessage> TYPE =
            new CustomPacketPayload.Type<>(SlopArmor.id("trims"));

    static final TrimsMessage NONE = new TrimsMessage(List.of());

    /** See {@link Worn}. */
    public record Entry(
            ResourceLocation pattern, int pieces, int step, List<ResourceLocation> helping) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC =
                StreamCodec.composite(
                        ResourceLocation.STREAM_CODEC,
                        Entry::pattern,
                        ByteBufCodecs.VAR_INT,
                        Entry::pieces,
                        ByteBufCodecs.VAR_INT,
                        Entry::step,
                        ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list(4)),
                        Entry::helping,
                        Entry::new);
    }

    static final StreamCodec<RegistryFriendlyByteBuf, TrimsMessage> CODEC =
            Entry.CODEC.apply(ByteBufCodecs.list(4)).map(TrimsMessage::new, TrimsMessage::trims);

    static TrimsMessage of(List<Worn> worn) {
        return new TrimsMessage(
                worn.stream()
                        .map(each ->
                                new Entry(
                                        each.pattern(), each.pieces(), each.step(), each.helping()))
                        .toList());
    }

    @Override
    public CustomPacketPayload.Type<TrimsMessage> type() {
        return TYPE;
    }
}
