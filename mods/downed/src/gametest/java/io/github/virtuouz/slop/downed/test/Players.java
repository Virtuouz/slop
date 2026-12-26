package io.github.virtuouz.slop.downed.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** The survival players of one test. Closing it takes them off the server. */
final class Players implements AutoCloseable {
    private final GameTestHelper helper;
    private final List<ServerPlayer> all = new ArrayList<>();

    Players(GameTestHelper helper) {
        this.helper = helper;
    }

    ServerPlayer join(double x, double z) {
        ServerPlayer player = join(new GameProfile(UUID.randomUUID(), "p" + all.size()));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(x, 2, z)));
        return player;
    }

    /** With what the server saved of them. */
    ServerPlayer join(GameProfile profile) {
        var server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player =
                new ServerPlayer(server, helper.getLevel(), profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        // Nothing hurts a player in their first three seconds.
        for (int i = 0; i < 61; i++) {
            player.tick();
        }
        all.add(player);
        return player;
    }

    void leave(ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        all.remove(player);
    }

    /** A blow that nobody survives. */
    void strike(ServerPlayer player, DamageSource source) {
        player.invulnerableTime = 0;
        player.hurt(source, 1000);
    }

    ServerPlayer down(double x, double z) {
        ServerPlayer player = join(x, z);
        strike(player, player.damageSources().cactus());
        helper.assertTrue(Downed.is(player) && player.isAlive(), "Not down");
        return player;
    }

    void near(double is, double should, double off, String what) {
        helper.assertTrue(
                Math.abs(is - should) <= off, what + " is " + is + " instead of " + should);
    }

    @Override
    public void close() {
        List.copyOf(all).forEach(this::leave);
    }
}
