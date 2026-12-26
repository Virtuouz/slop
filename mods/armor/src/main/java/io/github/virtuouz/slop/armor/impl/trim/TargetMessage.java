package io.github.virtuouz.slop.armor.impl.trim;

import io.github.virtuouz.slop.armor.SlopArmor;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** To a player: where their compass points, or nowhere, which makes it spin. */
public record TargetMessage(Optional<GlobalPos> target) implements CustomPacketPayload {
    static final TargetMessage NOWHERE = new TargetMessage(Optional.empty());

    public static final CustomPacketPayload.Type<TargetMessage> TYPE =
            new CustomPacketPayload.Type<>(SlopArmor.id("compass_target"));

    static final StreamCodec<RegistryFriendlyByteBuf, TargetMessage> CODEC =
            GlobalPos.STREAM_CODEC
                    .apply(ByteBufCodecs::optional)
                    .map(TargetMessage::new, TargetMessage::target)
                    .cast();

    @Override
    public CustomPacketPayload.Type<TargetMessage> type() {
        return TYPE;
    }
}
