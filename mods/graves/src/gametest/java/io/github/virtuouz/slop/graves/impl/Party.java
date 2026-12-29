package io.github.virtuouz.slop.graves.impl;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.mixin.EntityManagerAccessor;
import io.github.virtuouz.slop.graves.mixin.ServerLevelAccessor;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.impl.networking.RegistrationPayload;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The players of one test, on a floor of stone. Closing it takes them and their graves away. */
final class Party implements AutoCloseable {
    /** The end of the server, as far as a test can have one. */
    private static final class Crash extends Error {
        private static final long serialVersionUID = 1;
    }

    final GameTestHelper helper;
    final ServerLevel level;
    private final List<ServerPlayer> all = new ArrayList<>();
    private final Map<UUID, EmbeddedChannel> channels = new HashMap<>();
    private final List<UUID> known = new ArrayList<>();

    Party(GameTestHelper helper) {
        this.helper = helper;
        level = helper.getLevel();
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }

    GraveStore store() {
        return GraveStore.of(level.getServer());
    }

    ServerPlayer join(double x, double z) {
        ServerPlayer player = join(new GameProfile(UUID.randomUUID(), "g" + known.size()));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(at(x, 2, z));
        return player;
    }

    /** With what the server saved of them. */
    ServerPlayer join(GameProfile profile) {
        var server = level.getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(server, level, profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        channels.put(profile.getId(), new EmbeddedChannel(connection));
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        all.add(player);
        known.add(profile.getId());
        return player;
    }

    /** Somebody whose game has the mod, and what it is told. */
    ServerPlayer watcher(double x, double z) {
        ServerPlayer player = join(x, z);
        player.connection.handleCustomPayload(
                new ServerboundCustomPayloadPacket(
                        new RegistrationPayload(
                                RegistrationPayload.REGISTER,
                                List.of(
                                        Messages.Standing.TYPE.id(),
                                        Messages.Ended.TYPE.id(),
                                        Messages.Merchant.TYPE.id(),
                                        DealMessages.Deal.TYPE.id(),
                                        DealMessages.Goods.TYPE.id()))));
        told(player);
        return player;
    }

    /** The mod's messages since this was last asked. */
    List<CustomPacketPayload> told(ServerPlayer player) {
        List<CustomPacketPayload> messages = new ArrayList<>();
        sent(
                player,
                packet -> {
                    if (packet instanceof ClientboundCustomPayloadPacket custom
                            && custom.payload()
                                    .type()
                                    .id()
                                    .getNamespace()
                                    .equals(SlopGraves.MOD_ID)) {
                        messages.add(custom.payload());
                    }
                });
        return messages;
    }

    /** What they read in the chat since this or {@link #told} was last asked. */
    List<Component> chat(ServerPlayer player) {
        List<Component> lines = new ArrayList<>();
        sent(
                player,
                packet -> {
                    if (packet instanceof ClientboundSystemChatPacket line && !line.overlay()) {
                        lines.add(line.content());
                    }
                });
        return lines;
    }

    /** How many messages with particles since this or {@link #told} was last asked. */
    int particles(ServerPlayer player) {
        int[] count = {0};
        sent(
                player,
                packet -> count[0] += packet instanceof ClientboundLevelParticlesPacket ? 1 : 0);
        return count[0];
    }

    /** In which order a game heard of the merchant and of its horse. */
    List<String> order(ServerPlayer player, Entity sorrow) {
        List<String> order = new ArrayList<>();
        Consumer<Object> look =
                packet -> {
                    if (packet instanceof ClientboundCustomPayloadPacket custom
                            && custom.payload() instanceof Messages.Merchant told
                            && told.entity() == sorrow.getId()) {
                        order.add("merchant");
                    } else if (packet instanceof ClientboundAddEntityPacket added
                            && added.getId() == sorrow.getId()) {
                        order.add("horse");
                    }
                };
        sent(
                player,
                packet -> {
                    if (packet instanceof ClientboundBundlePacket bundle) {
                        bundle.subPackets().forEach(look);
                    } else {
                        look.accept(packet);
                    }
                });
        return order;
    }

    private void sent(ServerPlayer player, Consumer<Object> look) {
        EmbeddedChannel channel = channels.get(player.getUUID());
        // During a tick the server keeps its packets back until the end.
        channel.flush();
        channel.runPendingTasks();
        for (Object packet = channel.readOutbound();
                packet != null;
                packet = channel.readOutbound()) {
            look.accept(packet);
            ReferenceCountUtil.release(packet);
        }
    }

    void leave(ServerPlayer player) {
        level.getServer().getPlayerList().remove(player);
        all.remove(player);
    }

    ServerPlayer respawn(ServerPlayer player) {
        all.remove(player);
        ServerPlayer fresh =
                level.getServer()
                        .getPlayerList()
                        .respawn(player, false, Entity.RemovalReason.KILLED);
        // As when their game asks for it.
        fresh.connection.player = fresh;
        all.add(fresh);
        return fresh;
    }

    Vec3 at(double x, double y, double z) {
        return helper.absoluteVec(new Vec3(x, y, z));
    }

    static void die(ServerPlayer player) {
        player.hurt(player.damageSources().genericKill(), Float.MAX_VALUE);
    }

    /** The only grave of this player. */
    GraveRecord grave(ServerPlayer player) {
        List<GraveRecord> graves = graves(player);
        helper.assertTrue(graves.size() == 1, graves.size() + " graves instead of one");
        return graves.getFirst();
    }

    List<GraveRecord> graves(ServerPlayer player) {
        return store().all().stream()
                .filter(one -> one.owner().equals(player.getUUID()) && one.holds())
                .toList();
    }

    void use(ServerPlayer player, GraveRecord grave) {
        GraveKeeper.look(store(), level, grave.id());
        List<Bodies.Place> places =
                level.getEntitiesOfClass(
                        Bodies.Place.class,
                        AABB.ofSize(grave.pos(), 3, 3, 3),
                        one -> one.grave().equals(grave.id()));
        helper.assertTrue(places.size() == 1, places.size() + " places to click");
        player.interactOn(places.getFirst(), net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    /** Everywhere they can be: on this player, in their graves and lying around. */
    int count(ServerPlayer player, Item item) {
        int count = on(player, item);
        for (GraveRecord grave : graves(player)) {
            count += in(grave, item);
        }
        return count + lying(item);
    }

    static int on(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    static int in(GraveRecord grave, Item item) {
        return grave.kept().stream()
                .map(Kept::stack)
                .filter(stack -> stack.is(item))
                .mapToInt(ItemStack::getCount)
                .sum();
    }

    int lying(Item item) {
        return items().stream()
                .map(ItemEntity::getItem)
                .filter(stack -> stack.is(item))
                .mapToInt(ItemStack::getCount)
                .sum();
    }

    List<ItemEntity> items() {
        return level.getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(3));
    }

    void is(int is, int should, String what) {
        helper.assertTrue(is == should, what + ": " + is + " instead of " + should);
    }

    /**
     * The server dies at this step and starts again from what is on disk: the graves, the player's
     * file and the entities around.
     */
    ServerPlayer crash(Step step, ServerPlayer player, Runnable during) {
        Path file =
                level.getServer()
                        .getWorldPath(LevelResource.PLAYER_DATA_DIR)
                        .resolve(player.getStringUUID() + ".dat");
        byte[][] saved = new byte[1][];
        boolean crashed = false;
        Step.test =
                now -> {
                    if (now == step) {
                        saved[0] = read(file);
                        throw new Crash();
                    }
                };
        try {
            during.run();
        } catch (Crash e) {
            crashed = true;
        } finally {
            Step.test = now -> {};
        }
        helper.assertTrue(crashed, step + " never came");
        leave(player);
        write(file, saved[0]);
        GraveStore.forget();
        reloadItems(at(4.5, 2, 4.5));
        return join(player.getGameProfile());
    }

    /** Takes the items out of the world and puts in what the disk has. */
    private void reloadItems(Vec3 near) {
        GraveStore.of(level.getServer());
        items().forEach(Entity::discard);
        var storage =
                ((EntityManagerAccessor) ((ServerLevelAccessor) level).slopGraves$entities())
                        .slopGraves$storage();
        var loading =
                storage.loadEntities(new ChunkPos(net.minecraft.core.BlockPos.containing(near)));
        storage.flush(false);
        loading.join()
                .getEntities()
                .filter(one ->
                        one.getType() == EntityType.ITEM
                                && helper.getBounds().inflate(3).contains(one.position()))
                .forEach(level::addFreshEntity);
    }

    private static byte[] read(Path file) {
        try {
            return Files.readAllBytes(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void write(Path file, byte[] bytes) {
        try {
            Files.write(file, bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Runs with other settings. */
    static void with(GravesConfig config, Runnable run) {
        GravesConfig before = SlopGraves.CONFIG.get();
        SlopGraves.CONFIG.save(config);
        try {
            run.run();
        } finally {
            SlopGraves.CONFIG.save(before);
        }
    }

    @Override
    public void close() {
        List.copyOf(all).forEach(this::leave);
        for (GraveRecord grave : store().all()) {
            if (known.contains(grave.owner())) {
                store().put(grave.with(grave.state(), List.of(), 0, List.of()));
            }
        }
        items().forEach(Entity::discard);
        level.getEntitiesOfClass(Sorrow.class, helper.getBounds().inflate(3))
                .forEach(Entity::discard);
    }
}
