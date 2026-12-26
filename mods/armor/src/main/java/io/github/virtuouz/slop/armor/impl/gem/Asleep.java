package io.github.virtuouz.slop.armor.impl.gem;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Tells players who stands stiff in Coffin Sleep, themselves too: their game holds the body still.
 *
 * @param player the entity's number
 * @param ticks for how long, or 0 when they wake
 */
public record Asleep(int player, int ticks) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<Asleep> TYPE =
            new CustomPacketPayload.Type<>(SlopArmor.id("asleep"));
    private static final StreamCodec<ByteBuf, Asleep> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    Asleep::player,
                    ByteBufCodecs.VAR_INT,
                    Asleep::ticks,
                    Asleep::new);

    // In a player's game: until which tick of the entity.
    private static final Map<Player, Integer> SHOWN = new WeakHashMap<>();

    static void register() {
        PayloadTypeRegistry.playS2C().register(TYPE, CODEC);
    }

    static void tell(ServerPlayer player, int ticks) {
        Asleep message = new Asleep(player.getId(), ticks);
        send(player, message);
        PlayerLookup.tracking(player).forEach(other -> send(other, message));
    }

    private static void send(ServerPlayer to, Asleep message) {
        if (ServerPlayNetworking.canSend(to, TYPE)) {
            ServerPlayNetworking.send(to, message);
        }
    }

    /** For the player's game. */
    public static void show(Player player, int ticks) {
        SHOWN.put(player, player.tickCount + ticks);
    }

    /** On the server as it is, in a player's game as far as it was told. */
    public static boolean is(Player player) {
        if (player instanceof ServerPlayer server) {
            return Coffin.asleep(server);
        }
        return player.level().isClientSide() && player.tickCount < SHOWN.getOrDefault(player, 0);
    }

    @Override
    public CustomPacketPayload.Type<Asleep> type() {
        return TYPE;
    }
}
