package io.github.virtuouz.slop.mobaffixes.test;

import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Real players in an arena of their own, and the bosses they fight. */
final class Party {
    /** The three ways a player can be gone in the middle of a mechanic. */
    enum Gone {
        DIES,
        LEAVES,
        CHANGES_WORLD
    }

    final GameTestHelper helper;
    final Arena arena;
    final List<ServerPlayer> players = new ArrayList<>();
    private final List<Mob> bosses = new ArrayList<>();

    /**
     * @param number a place of its own
     * @param spots where each player stands, as x and z from the middle
     */
    Party(GameTestHelper helper, int number, double[]... spots) {
        this.helper = helper;
        arena = Arena.at(level(helper), 9500 + number, 20);
        for (double[] spot : spots) {
            join(spot[0], spot[1]);
        }
    }

    static double[] at(double x, double z) {
        return new double[] {x, z};
    }

    private static ServerLevel level(GameTestHelper helper) {
        return helper.getLevel();
    }

    ServerLevel level() {
        return helper.getLevel();
    }

    ServerPlayer join(double x, double z) {
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "party"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level().getServer(),
                        level(),
                        cookie.gameProfile(),
                        cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        players.add(player);
        move(player, x, z);
        return player;
    }

    void move(ServerPlayer player, double x, double z) {
        Vec3 spot = arena.spot(x, z);
        player.teleportTo(level(), spot.x, spot.y, spot.z, 0, 0);
        player.setOnGround(true);
    }

    Mob boss(Keyword title, EntityType<? extends Mob> type, double x, double z) {
        Mob boss = arena.boss(new Arena.Boss(title, type), Tier.NETHERITE, x, z);
        boss.setOnGround(true);
        bosses.add(boss);
        // Otherwise it starts a move of its own before the test does.
        TestMobs.onlyMoves(boss, title);
        return boss;
    }

    /** Each of them hurts it a little, so that it knows they are all in the fight. */
    void engage(Mob boss) {
        for (ServerPlayer player : players) {
            hit(boss, player, 4);
        }
        boss.setTarget(players.getFirst());
    }

    void hit(Mob boss, ServerPlayer player, float amount) {
        boss.invulnerableTime = 0;
        boss.hurt(level().damageSources().playerAttack(player), amount);
    }

    /** Hits until it has lost this much health. */
    void take(Mob boss, ServerPlayer player, float health) {
        float aim = boss.getHealth() - health;
        for (int i = 0; i < 1000 && boss.getHealth() > aim + 0.001F && boss.isAlive(); i++) {
            float before = boss.getHealth();
            hit(boss, player, Math.min(4, boss.getHealth() - aim));
            if (boss.getHealth() >= before) {
                hit(boss, player, 8);
            }
        }
    }

    void remove(ServerPlayer player, Gone how) {
        switch (how) {
            case DIES -> player.kill();
            case LEAVES ->
                    player.connection.onDisconnect(
                            new DisconnectionDetails(Component.literal("left")));
            case CHANGES_WORLD ->
                    player.teleportTo(level().getServer().getLevel(Level.NETHER), 0, 100, 0, 0, 0);
        }
    }

    void end() {
        for (ServerPlayer player : players) {
            if (level().getServer().getPlayerList().getPlayers().contains(player)) {
                level().getServer().getPlayerList().remove(player);
            }
        }
        arena.close(bosses.toArray(Mob[]::new));
        helper.succeed();
    }
}
