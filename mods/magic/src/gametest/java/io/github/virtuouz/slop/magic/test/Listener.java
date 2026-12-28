package io.github.virtuouz.slop.magic.test;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.impl.networking.RegistrationPayload;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** A player whose game understands one of the mod's messages, and what of it was sent to them. */
final class Listener<T extends CustomPacketPayload> {
    final ServerPlayer player;
    private final EmbeddedChannel sent;
    private final CustomPacketPayload.Type<T> type;

    Listener(GameTestHelper helper, Vec3 at, CustomPacketPayload.Type<T> type) {
        this.type = type;
        var level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "magic-viewer"), false);
        player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        sent = new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.connection.handleCustomPayload(
                new ServerboundCustomPayloadPacket(
                        new RegistrationPayload(RegistrationPayload.REGISTER, List.of(type.id()))));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(at));
        told();
    }

    /** What came since this was last asked. */
    @SuppressWarnings("unchecked")
    List<T> told() {
        // During a tick the server keeps its packets back until the end.
        sent.flush();
        sent.runPendingTasks();
        List<T> messages = new ArrayList<>();
        for (Object packet = sent.readOutbound(); packet != null; packet = sent.readOutbound()) {
            if (packet instanceof ClientboundCustomPayloadPacket custom
                    && custom.payload().type().equals(type)) {
                messages.add((T) custom.payload());
            }
            ReferenceCountUtil.release(packet);
        }
        return messages;
    }
}
