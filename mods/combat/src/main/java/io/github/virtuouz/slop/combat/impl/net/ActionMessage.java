package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Tells the players nearby that someone swings, rolls or blocks, so that their games can show it. A
 * perfect block is told to the one who blocked too.
 *
 * @param entity who
 * @param kind {@link #LIGHT}, {@link #HEAVY}, {@link #ROLL}, {@link #BLOCK} or {@link #PERFECT}
 * @param step a swing's place in the light combo, or for a block 1 up and 0 down
 * @param length how long it takes, in ticks
 * @param x a roll's direction in the world, with {@code z}
 */
public record ActionMessage(int entity, int kind, int step, float length, float x, float z)
        implements CustomPacketPayload {
    public static final int LIGHT = 0;
    public static final int HEAVY = 1;
    public static final int ROLL = 2;
    public static final int BLOCK = 3;
    public static final int PERFECT = 4;

    public static final CustomPacketPayload.Type<ActionMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "action"));

    static final StreamCodec<FriendlyByteBuf, ActionMessage> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    ActionMessage::entity,
                    ByteBufCodecs.VAR_INT,
                    ActionMessage::kind,
                    ByteBufCodecs.VAR_INT,
                    ActionMessage::step,
                    ByteBufCodecs.FLOAT,
                    ActionMessage::length,
                    ByteBufCodecs.FLOAT,
                    ActionMessage::x,
                    ByteBufCodecs.FLOAT,
                    ActionMessage::z,
                    ActionMessage::new);

    /** To everyone whose game shows the player and has the mod, but not to the player. */
    public static void showOthers(ServerPlayer player, CustomPacketPayload message) {
        for (ServerPlayer other : PlayerLookup.tracking(player)) {
            if (other != player && ServerPlayNetworking.canSend(other, message.type())) {
                ServerPlayNetworking.send(other, message);
            }
        }
    }

    @Override
    public CustomPacketPayload.Type<ActionMessage> type() {
        return TYPE;
    }
}
