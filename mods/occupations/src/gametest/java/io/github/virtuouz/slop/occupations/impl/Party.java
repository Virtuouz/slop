package io.github.virtuouz.slop.occupations.impl;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** The survival players of one test. Closing it takes them off the server. */
final class Party implements AutoCloseable {

    private final GameTestHelper helper;
    private final List<ServerPlayer> all = new ArrayList<>();

    Party(GameTestHelper helper) {
        this.helper = helper;
    }

    ServerPlayer join(Vec3 pos) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "o" + all.size());
        var server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player =
                new ServerPlayer(server, helper.getLevel(), profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(pos));
        all.add(player);
        return player;
    }

    void leave(ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        all.remove(player);
    }

    @Override
    public void close() {
        List.copyOf(all).forEach(this::leave);
    }
}
