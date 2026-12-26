package io.github.virtuouz.slop.armor.impl.gem;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What a player's game does or asks for with a gem. The server checks each. */
public record GemMove(Kind kind) implements CustomPacketPayload {
    public enum Kind {
        LEAP,
        SLEEP,
        CLING,
        LET_GO,
        /** The skill key, where Slop Weapons with its own isn't there. */
        SKILL
    }

    public static final CustomPacketPayload.Type<GemMove> TYPE =
            new CustomPacketPayload.Type<>(SlopArmor.id("gem_move"));
    private static final StreamCodec<ByteBuf, GemMove> CODEC =
            ByteBufCodecs.idMapper(
                            i -> Kind.values()[Math.floorMod(i, Kind.values().length)],
                            Kind::ordinal)
                    .map(GemMove::new, GemMove::kind);

    // Mashing the key mustn't ask more often than this.
    private static final int SKILL_TICKS = 10;
    private static final Map<Player, Integer> PRESSED = new WeakHashMap<>();

    static void register() {
        PayloadTypeRegistry.playC2S().register(TYPE, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(
                TYPE, (payload, context) -> run(context.player(), payload.kind()));
    }

    static void run(ServerPlayer player, Kind kind) {
        switch (kind) {
            case LEAP -> {
                if (!Leap.leap(player)) {
                    // Their game went up already.
                    player.connection.send(
                            new ClientboundSetEntityMotionPacket(
                                    player.getId(), new Vec3(0, -0.1, 0)));
                }
            }
            case SLEEP -> Coffin.sleep(player);
            case CLING -> Patience.cling(player);
            case LET_GO -> Patience.letGo(player);
            case SKILL -> {
                int now = player.server.getTickCount();
                Integer last = PRESSED.get(player);
                if (last == null || now - last >= SKILL_TICKS || now < last) {
                    PRESSED.put(player, now);
                    ActiveGems.skill(player);
                }
            }
        }
    }

    @Override
    public CustomPacketPayload.Type<GemMove> type() {
        return TYPE;
    }
}
