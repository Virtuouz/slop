package io.github.virtuouz.slop.armor.impl.trim;

import io.github.virtuouz.slop.armor.SlopArmor;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** To the player whose elytra beat: for how many ticks they push. */
public record BeatMessage(int ticks) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<BeatMessage> TYPE =
            new CustomPacketPayload.Type<>(SlopArmor.id("beat"));

    static final StreamCodec<RegistryFriendlyByteBuf, BeatMessage> CODEC =
            ByteBufCodecs.VAR_INT.map(BeatMessage::new, BeatMessage::ticks).cast();

    @Override
    public CustomPacketPayload.Type<BeatMessage> type() {
        return TYPE;
    }
}
