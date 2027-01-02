package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** One collision-checked segment. The same step indexes the knight and every contact. */
public record RushMessage(int knight, int step, int entity, Vec3 from, Vec3 to)
        implements CustomPacketPayload {
    public static final Type<RushMessage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "shield_rush"));
    static final StreamCodec<FriendlyByteBuf, RushMessage> CODEC =
            StreamCodec.of(
                    (b, m) -> {
                        b.writeVarInt(m.knight);
                        b.writeVarInt(m.step);
                        b.writeVarInt(m.entity);
                        b.writeVec3(m.from);
                        b.writeVec3(m.to);
                    },
                    b ->
                            new RushMessage(
                                    b.readVarInt(),
                                    b.readVarInt(),
                                    b.readVarInt(),
                                    b.readVec3(),
                                    b.readVec3()));

    @Override
    public Type<RushMessage> type() {
        return TYPE;
    }

    public static void send(ServerPlayer knight, int step, Entity body, Vec3 from) {
        publish(knight, new RushMessage(knight.getId(), step, body.getId(), from, body.position()));
    }

    /** Advance moves on each of three contacts. Present that distance on the shared rush clock. */
    public static void advance(ServerPlayer player, Vec3 from) {
        int span = 5;
        for (int j = 0; j < span; j++) {
            publish(
                    player,
                    new RushMessage(
                            player.getId(),
                            j + 1,
                            player.getId(),
                            from.lerp(player.position(), j / (double) span),
                            from.lerp(player.position(), (j + 1) / (double) span)));
        }
    }

    private static void publish(ServerPlayer knight, RushMessage message) {
        if (ServerPlayNetworking.canSend(knight, TYPE)) ServerPlayNetworking.send(knight, message);
        for (var watcher : PlayerLookup.tracking(knight))
            if (watcher != knight && ServerPlayNetworking.canSend(watcher, TYPE))
                ServerPlayNetworking.send(watcher, message);
    }
}
