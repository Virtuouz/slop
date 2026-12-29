package io.github.virtuouz.slop.vigils.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.vigils.fire.Fire;
import io.github.virtuouz.slop.vigils.fire.Fires;
import io.github.virtuouz.slop.vigils.fire.Known;
import io.github.virtuouz.slop.vigils.fire.Vigil;
import io.github.virtuouz.slop.vigils.fire.Visits;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The players and fires of one test. Closing it takes the players off the server. */
final class Stage implements AutoCloseable {
    static final String EMPTY = "fabric-gametest-api-v1:empty";

    final GameTestHelper helper;
    private final List<ServerPlayer> players = new ArrayList<>();
    private final Map<ServerPlayer, EmbeddedChannel> lines = new HashMap<>();

    /** Lays a floor, so that everybody stands on something. */
    Stage(GameTestHelper helper) {
        this.helper = helper;
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }

    ServerPlayer join(double x, double z) {
        ServerPlayer player = join(new GameProfile(UUID.randomUUID(), "p" + players.size()));
        player.setGameMode(GameType.SURVIVAL);
        put(player, x, z);
        return player;
    }

    void put(ServerPlayer player, double x, double z) {
        player.setPos(helper.absoluteVec(new Vec3(x, 2, z)));
        player.setOnGround(true);
    }

    /** With what the server saved of them. */
    ServerPlayer join(GameProfile profile) {
        var server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player =
                new ServerPlayer(server, helper.getLevel(), profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel line = new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        // Nothing hurts a player in their first three seconds.
        for (int i = 0; i < 61; i++) {
            player.tick();
        }
        player.setOnGround(true);
        players.add(player);
        lines.put(player, line);
        return player;
    }

    /** As when their game closes. */
    void leave(ServerPlayer player) {
        player.connection.onDisconnect(new DisconnectionDetails(Component.literal("gone")));
        players.remove(player);
    }

    /** Whether the player was told this at some time. */
    boolean wasTold(ServerPlayer player, String key) {
        EmbeddedChannel line = lines.get(player);
        line.flush();
        line.runPendingTasks();
        return line.outboundMessages().stream()
                .anyMatch(packet ->
                        packet instanceof ClientboundSystemChatPacket said
                                && said.content().getContents()
                                        instanceof TranslatableContents words
                                && words.getKey().equals("slop_vigils." + key));
    }

    void told(ServerPlayer player, String key) {
        helper.assertTrue(wasTold(player, key), "Wasn't told: " + key);
    }

    /** The player places a fire with their own hands. */
    Fire place(ServerPlayer by, int x, int z, ItemStack stack) {
        BlockPos floor = helper.absolutePos(new BlockPos(x, 1, z));
        by.setItemInHand(InteractionHand.MAIN_HAND, stack);
        by.gameMode.useItemOn(
                by,
                by.serverLevel(),
                stack,
                InteractionHand.MAIN_HAND,
                new BlockHitResult(
                        Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false));
        return at(by.serverLevel(), floor.above());
    }

    Fire place(ServerPlayer by, int x, int z) {
        return place(by, x, z, new ItemStack(Vigil.ITEM));
    }

    Fire at(ServerLevel level, BlockPos pos) {
        GlobalPos at = GlobalPos.of(level.dimension(), pos);
        return Fires.of(level.getServer()).all().stream()
                .filter(fire -> fire.at().equals(at))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No fire at " + pos.toShortString()));
    }

    /** Where a second fire has room: high above the first, on a floor of its own. */
    Fire far(ServerPlayer by) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 5, z, Blocks.STONE);
            }
        }
        BlockPos pos = helper.absolutePos(new BlockPos(4, 6, 4));
        ServerLevel level = helper.getLevel();
        var state = Vigil.BLOCK.defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        Vigil.BLOCK.setPlacedBy(level, pos, state, by, new ItemStack(Vigil.ITEM));
        return at(level, pos);
    }

    void travel(ServerPlayer player, Fire from, Fire to) {
        Visits.travel(player, from.id(), to.id());
    }

    ServerPlayer traveler(Fire from, Fire to) {
        ServerPlayer player = join(3.5, 5.5);
        Known.teach(player, from);
        Known.teach(player, to);
        travel(player, from, to);
        return player;
    }

    @Override
    public void close() {
        List.copyOf(players).forEach(this::leave);
    }
}
