package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The server's dual wielding settings, so that a player's game makes the same pairs.
 *
 * @param json the {@code dual} part of its config
 */
public record DualSettingsMessage(String json) implements CustomPacketPayload {
    public static final int LONGEST = 262_144;

    public static final Type<DualSettingsMessage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "dual_settings"));

    static final StreamCodec<FriendlyByteBuf, DualSettingsMessage> CODEC =
            ByteBufCodecs.stringUtf8(LONGEST)
                    .map(DualSettingsMessage::new, DualSettingsMessage::json)
                    .cast();

    @Override
    public Type<DualSettingsMessage> type() {
        return TYPE;
    }
}
