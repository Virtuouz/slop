package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;

public final class JoinCheckGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void playerWithoutTheEngineIsToldWhatToInstall(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        // A connection that never said which mod messages it can receive, like a vanilla game.
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        var handler =
                new ServerConfigurationPacketListenerImpl(
                        server,
                        connection,
                        CommonListenerCookie.createInitial(
                                new GameProfile(UUID.randomUUID(), "no-engine"), false));

        ServerConfigurationConnectionEvents.CONFIGURE
                .invoker()
                .onSendConfiguration(handler, server);

        Object sent = channel.readOutbound();
        helper.assertTrue(
                sent instanceof ClientboundDisconnectPacket, "Expected a disconnect, got " + sent);
        String reason = ((ClientboundDisconnectPacket) sent).reason().getString();
        helper.assertTrue(
                reason.contains(
                        "Install the same versions of Slop Combat and Fabric API as the server, then reconnect."),
                "Unclear message: " + reason);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void engineCountsAsActive(GameTestHelper helper) {
        helper.assertTrue(CombatSignals.isActive(), "The engine is installed");
        helper.succeed();
    }
}
