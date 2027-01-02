package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

public record OpenMessage(int entity, int left, boolean fallen) implements CustomPacketPayload {
    public static final Type<OpenMessage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "shield_pose"));
    static final StreamCodec<FriendlyByteBuf, OpenMessage> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    OpenMessage::entity,
                    ByteBufCodecs.VAR_INT,
                    OpenMessage::left,
                    ByteBufCodecs.BOOL,
                    OpenMessage::fallen,
                    OpenMessage::new);

    @Override
    public Type<OpenMessage> type() {
        return TYPE;
    }

    public static void send(Mob mob, int left, boolean fallen) {
        var message = new OpenMessage(mob.getId(), left, fallen);
        for (var player : PlayerLookup.tracking(mob)) {
            if (ServerPlayNetworking.canSend(player, TYPE))
                ServerPlayNetworking.send(player, message);
        }
    }
}
