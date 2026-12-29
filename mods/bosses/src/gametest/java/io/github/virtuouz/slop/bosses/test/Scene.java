package io.github.virtuouz.slop.bosses.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A bedrock floor of its own, high and far from other tests, with real players and bosses. */
final class Scene {
    /** Longer than every arrival but Bula's. */
    static final int ARRIVED = 55;

    private static final int HALF = 24;
    private static final int HEIGHT = 40;
    // The test world is kept between runs, and a failed test leaves its bosses behind.
    private static final int ROW = 300_000 + ThreadLocalRandom.current().nextInt(4096) * 512;

    // Two tests in one place would stop each other's chunks and remove each other's bosses.
    private static final Set<Integer> TAKEN = new HashSet<>();

    final GameTestHelper helper;
    final ServerLevel level;
    final BlockPos floor;
    private final List<ServerPlayer> players = new ArrayList<>();
    private final List<Boss> bosses = new ArrayList<>();
    private final List<ChunkPos> more = new ArrayList<>();
    private final Map<ServerPlayer, EmbeddedChannel> channels = new HashMap<>();

    /**
     * @param number a place of its own, farther from the others than any boss notices. If another
     *     test has it already, this one gets one farther away
     */
    Scene(GameTestHelper helper, int number) {
        this.helper = helper;
        level = helper.getLevel();
        int place = number;
        while (!TAKEN.add(place)) {
            place += 1000;
        }
        floor = new BlockPos(300_000 + place * 512, HEIGHT, ROW);
        keepTicking();
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        floor.offset(-HALF, 0, -HALF), floor.offset(HALF, 0, HALF))) {
            level.setBlock(pos, Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private List<ChunkPos> chunks() {
        return Stream.concat(
                        ChunkPos.rangeClosed(
                                new ChunkPos(floor.offset(-HALF, 0, -HALF)),
                                new ChunkPos(floor.offset(HALF, 0, HALF))),
                        more.stream())
                .toList();
    }

    /** Tests tick much faster than chunks load, so asking for them isn't enough. */
    private void keepTicking() {
        chunks().forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        long giveUp = System.nanoTime() + TimeUnit.SECONDS.toNanos(45);
        while (!chunks().stream().allMatch(this::ticking) && System.nanoTime() < giveUp) {
            if (!level.getChunkSource().pollTask()) {
                LockSupport.parkNanos(100_000);
            }
        }
        if (!chunks().stream().allMatch(this::ticking)) {
            throw new GameTestAssertException("the chunks around the test don't tick");
        }
    }

    /** Another chunk that ticks until the scene ends, for what stands beside its floor. */
    void alsoTicking(BlockPos at) {
        more.add(new ChunkPos(at));
        keepTicking();
    }

    private boolean ticking(ChunkPos pos) {
        return level.isPositionEntityTicking(pos.getWorldPosition());
    }

    /** Standing on the floor, this far from its middle. */
    Vec3 spot(double x, double z) {
        return new Vec3(floor.getX() + x, floor.getY() + 1, floor.getZ() + z);
    }

    ServerPlayer player(double x, double z) {
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "fighter"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        players.add(player);
        channels.put(player, channel);
        move(player, spot(x, z));
        return player;
    }

    void move(ServerPlayer player, Vec3 to) {
        player.teleportTo(level, to.x, to.y, to.z, 0, 0);
        player.setOnGround(true);
    }

    /** Every line that the chat has shown them. */
    List<String> heard(ServerPlayer player) {
        // The server holds everything back until the end of its tick.
        channels.get(player).flushOutbound();
        return channels.get(player).outboundMessages().stream()
                .filter(ClientboundSystemChatPacket.class::isInstance)
                .map(packet -> ((ClientboundSystemChatPacket) packet).content().getString())
                .toList();
    }

    /** All that their game has been sent. */
    Queue<Object> seen(ServerPlayer player) {
        return channels.get(player).outboundMessages();
    }

    /** What of it shows how a boss ends: its events, its bar, sounds, and that it is gone. */
    List<String> seen(ServerPlayer player, Boss boss) {
        List<String> lines = new ArrayList<>();
        for (Object packet : seen(player)) {
            switch (packet) {
                case ClientboundEntityEventPacket event when event.getEntity(level) == boss ->
                        lines.add("event " + event.getEventId());
                case ClientboundBossEventPacket bar -> lines.add("bar");
                case ClientboundSoundPacket sound ->
                        lines.add("sound " + sound.getSound().getRegisteredName());
                case ClientboundRemoveEntitiesPacket gone
                        when gone.getEntityIds().contains(boss.getId()) ->
                        lines.add("gone");
                default -> {}
            }
        }
        return lines;
    }

    void leave(ServerPlayer player) {
        player.connection.onDisconnect(new DisconnectionDetails(Component.literal("left")));
    }

    /** Summoned as the command does, facing south. */
    Boss boss(String name, double x, double z) {
        Boss boss = Bosses.type(name).create(level);
        boss.moveTo(spot(x, z).x, spot(x, z).y, spot(x, z).z, 0, 0);
        boss.finalizeSpawn(
                level,
                level.getCurrentDifficultyAt(boss.blockPosition()),
                MobSpawnType.COMMAND,
                null);
        level.addFreshEntity(boss);
        boss.setOnGround(true);
        bosses.add(boss);
        return boss;
    }

    /** One that doesn't walk. Everything the mod does with it still happens. */
    Boss still(String name, double x, double z) {
        Boss boss = boss(name, x, z);
        boss.setNoAi(true);
        return boss;
    }

    /** Ends with the scene too. */
    void keep(Boss boss) {
        bosses.add(boss);
    }

    void hit(Boss boss, ServerPlayer player, float amount) {
        boss.invulnerableTime = 0;
        boss.hurt(level.damageSources().playerAttack(player), amount);
    }

    List<ItemEntity> drops(Boss boss) {
        return level.getEntitiesOfClass(
                ItemEntity.class, new AABB(boss.blockPosition()).inflate(8));
    }

    void check(boolean that, String message) {
        helper.assertTrue(that, message);
    }

    void near(double actual, double expected, double slack, String what) {
        check(
                Math.abs(actual - expected) <= slack,
                what + ": expected " + expected + ", but is " + actual);
    }

    /** Runs a step this many ticks from the test's start. */
    void after(int ticks, Runnable step) {
        helper.runAtTickTime(ticks, step);
    }

    void end() {
        close();
        helper.succeed();
    }

    /** For a test with a second one of these, which only one of them ends. */
    void close() {
        for (ServerPlayer player : players) {
            if (level.getServer().getPlayerList().getPlayers().contains(player)) {
                level.getServer().getPlayerList().remove(player);
            }
        }
        bosses.forEach(Boss::discard);
        level.getEntitiesOfClass(ItemEntity.class, new AABB(floor).inflate(HALF))
                .forEach(ItemEntity::discard);
        release();
    }

    /** Lets its chunks be unloaded. */
    void release() {
        chunks().forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false));
    }

    /** Whether none of its chunks is loaded any more. Loads none itself. */
    boolean isGone() {
        return chunks().stream()
                .allMatch(chunk -> level.getChunkSource().getChunkNow(chunk.x, chunk.z) == null);
    }

    /** Loads its chunks again. What was in them comes a little later. */
    void load() {
        keepTicking();
    }
}
