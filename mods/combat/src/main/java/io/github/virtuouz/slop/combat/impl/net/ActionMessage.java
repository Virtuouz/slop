package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.StepWay;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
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
 * @param way which of the attack's choices a swing is
 * @param x a roll's direction in the world, with {@code z}
 */
public record ActionMessage(
        int entity, int kind, int step, float length, StepWay way, float x, float z)
        implements CustomPacketPayload {
    public static final int LIGHT = 0;
    public static final int HEAVY = 1;
    public static final int ROLL = 2;
    public static final int BLOCK = 3;
    public static final int PERFECT = 4;
    public static final int RECOIL = 5;
    public static final int BROKEN = 6;
    public static final int SHIELD_PERFECT = 7;

    public static final CustomPacketPayload.Type<ActionMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "action"));

    static final StreamCodec<FriendlyByteBuf, ActionMessage> CODEC =
            StreamCodec.of(
                    (to, message) -> {
                        to.writeVarInt(message.entity);
                        to.writeVarInt(message.kind);
                        to.writeVarInt(message.step);
                        to.writeFloat(message.length);
                        to.writeEnum(message.way);
                        to.writeFloat(message.x);
                        to.writeFloat(message.z);
                    },
                    from ->
                            new ActionMessage(
                                    from.readVarInt(),
                                    from.readVarInt(),
                                    from.readVarInt(),
                                    from.readFloat(),
                                    from.readEnum(StepWay.class),
                                    from.readFloat(),
                                    from.readFloat()));

    /** Anything but an attack that the player directed. */
    public ActionMessage(int entity, int kind, int step, float length, float x, float z) {
        this(entity, kind, step, length, StepWay.NONE, x, z);
    }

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
