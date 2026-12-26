package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.Steering;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * A player's game asks to swing. It says nothing about the weapon: the server looks for itself.
 *
 * @param number counts up with every swing, so that hits can be told apart
 * @param kind {@link #LIGHT} or {@link #HEAVY}
 * @param held the movement keys held, as {@link Steering#code} writes them
 */
public record AttackMessage(int number, int kind, int held) implements CustomPacketPayload {
    public static final int LIGHT = 0;
    public static final int HEAVY = 1;

    public static final CustomPacketPayload.Type<AttackMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "attack"));

    static final StreamCodec<FriendlyByteBuf, AttackMessage> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    AttackMessage::number,
                    ByteBufCodecs.VAR_INT,
                    AttackMessage::kind,
                    ByteBufCodecs.VAR_INT,
                    AttackMessage::held,
                    AttackMessage::new);

    /** Without a movement key. */
    public AttackMessage(int number, int kind) {
        this(number, kind, Steering.NONE.code());
    }

    @Override
    public CustomPacketPayload.Type<AttackMessage> type() {
        return TYPE;
    }
}
