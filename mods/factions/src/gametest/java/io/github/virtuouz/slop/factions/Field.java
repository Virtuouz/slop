package io.github.virtuouz.slop.factions;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Each batch has a walled field at its own height, far from the other tests. */
final class Field implements AutoCloseable {
    static final boolean LOADED = FabricLoader.getInstance().isModLoaded("slop_factions");
    private final GameTestHelper helper;
    private final int high;
    private final List<Entity> all = new ArrayList<>();
    private final List<ServerPlayer> players = new ArrayList<>();
    final ServerPlayer player;

    Field(GameTestHelper helper, int high, int size) {
        this.helper = helper;
        this.high = high;
        helper.setNight();
        for (int x = 0; x <= size; x++) {
            for (int z = 0; z <= size; z++) {
                helper.setBlock(x, high - 1, z, Blocks.STONE);
                if (x == 0 || x == size || z == 0 || z == size) {
                    for (int y = 0; y < 3; y++) helper.setBlock(x, high + y, z, Blocks.STONE);
                }
            }
        }
        player = join();
        if (LOADED) Settings.enable(true);
    }

    ServerPlayer join() {
        var level = helper.getLevel();
        int number = high * 10 + players.size();
        var profile = new GameProfile(new UUID(552, number), "watch" + number);
        var cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer guest =
                new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, guest, cookie);
        guest.setGameMode(GameType.CREATIVE);
        guest.setPos(helper.absoluteVec(new Vec3(3, high + 4, 3)));
        guest.setNoGravity(true);
        players.add(guest);
        return guest;
    }

    <T extends Mob> T spawn(EntityType<T> type, double x, double z) {
        T mob = helper.spawn(type, new Vec3(x, high, z));
        mob.getRandom().setSeed(552L + all.size());
        all.add(mob);
        return mob;
    }

    @Override
    public void close() {
        all.forEach(Entity::discard);
        players.forEach(helper.getLevel().getServer().getPlayerList()::remove);
        if (LOADED) Settings.enable(false);
    }

    static final class Settings {
        private Settings() {}

        static void enable(boolean enabled) {
            if (!SlopFactions.CONFIG.save(new Rules(enabled, 20, 16, 48, 25, false, 10, 25))) {
                throw new IllegalStateException("Cannot change test settings");
            }
        }
    }
}
