package io.github.virtuouz.slop.core.test;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.core.api.memory.Fact;
import io.github.virtuouz.slop.core.api.memory.Facts;
import io.github.virtuouz.slop.core.api.memory.Signal;
import io.github.virtuouz.slop.core.api.memory.Signals;
import io.github.virtuouz.slop.core.impl.FactRules;
import io.github.virtuouz.slop.core.impl.FactStore;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.DimensionDataStorage;

public final class FactGameTest implements FabricGameTest {
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_core_test", path);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void unknownFactsNeverHappened(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Facts world = Facts.world(server);
        ResourceLocation id = id("unknown/" + UUID.randomUUID());
        helper.assertTrue(world.get(id).equals(Fact.NEVER), "never");
        helper.assertTrue(!Facts.player(server, UUID.randomUUID()).happened(id), "nor a player");
        world.clear(id);
        world.record(id);
        Fact twice = world.record(id);
        long now = server.overworld().getGameTime();
        helper.assertTrue(twice.equals(new Fact(2, now, now)), "counted: " + twice);
        world.set(id, 7);
        helper.assertTrue(world.get(id).count() == 7, "set");
        world.clear(id);
        helper.assertTrue(!world.happened(id), "cleared");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void dataSaysWhatASignalSets(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        String name = "n" + UUID.randomUUID();
        ResourceLocation seen = ResourceLocation.fromNamespaceAndPath("somemod", "seen/" + name);
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        Facts world = Facts.world(server);
        long any = world.get(id("any")).count();
        long[] heard = new long[1];
        Signals.SENT.register((where, signal) -> {
            if (signal.players().contains(first)) {
                heard[0] = Facts.world(where).get(seen).count();
            }
        });
        // Nobody of these is online.
        Signals.send(
                server,
                new Signal(
                        id("thing"),
                        Map.of("kind", "counted", "what", "somemod:" + name),
                        Set.of(first, second)));
        helper.assertTrue(world.get(seen).count() == 1, "from the values");
        helper.assertTrue(heard[0] == 1, "recorded before listeners hear of it");
        helper.assertTrue(world.get(id("any")).count() == any + 1, "once, though two files say so");
        helper.assertTrue(!world.happened(id("mine")), "only for players");
        for (UUID player : Set.of(first, second)) {
            Facts record = Facts.player(server, player);
            helper.assertTrue(record.get(seen).count() == 1, "in their record");
            helper.assertTrue(record.happened(id("mine")), "their own");
        }
        Signals.send(server, new Signal(id("thing"), Map.of("what", "somemod:" + name), Set.of()));
        helper.assertTrue(world.get(seen).count() == 1, "the filter keeps others out");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void brokenFilesAreLeftOut(GameTestHelper helper) {
        Set<ResourceLocation> loaded = FactRules.loaded();
        helper.assertTrue(loaded.contains(id("counted")), "a good one: " + loaded);
        helper.assertTrue(!loaded.contains(id("broken_json")), "bad JSON");
        helper.assertTrue(!loaded.contains(id("broken_fact")), "bad fact ID");
        helper.succeed();
    }

    /**
     * What a restart does: written to disk, and read from there by a storage that knows nothing.
     */
    @GameTest(template = EMPTY_STRUCTURE)
    public void factsAreReadBackFromDisk(GameTestHelper helper) throws IOException {
        MinecraftServer server = helper.getLevel().getServer();
        ResourceLocation gone =
                ResourceLocation.fromNamespaceAndPath("a_removed_mod", "slain/something");
        UUID player = UUID.randomUUID();
        Fact world = Facts.world(server).set(gone, 3);
        Fact own = Facts.player(server, player).record(gone);
        Path folder = Files.createTempDirectory("slop-facts");
        DimensionDataStorage out = storage(helper, folder);
        FactStore store = FactStore.of(server);
        store.setDirty();
        out.set(FactStore.NAME, store);
        out.save();
        // Saving under another storage mustn't keep the world's own save from writing it.
        store.setDirty();
        FactStore read = storage(helper, folder).computeIfAbsent(FactStore.FACTORY, FactStore.NAME);
        helper.assertTrue(read != store, "read anew");
        helper.assertTrue(read.get(null, gone).equals(world), "the world's");
        helper.assertTrue(read.get(player, gone).equals(own), "the player's");
        try (var files = Files.list(folder)) {
            files.forEach(file -> file.toFile().delete());
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
        Files.delete(folder);
        Facts.world(server).clear(gone);
        helper.succeed();
    }

    private static DimensionDataStorage storage(GameTestHelper helper, Path folder) {
        return new DimensionDataStorage(
                folder.toFile(),
                helper.getLevel().getServer().getFixerUpper(),
                helper.getLevel().registryAccess());
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theCommandWorksFromEveryDimension(GameTestHelper helper)
            throws CommandSyntaxException {
        MinecraftServer server = helper.getLevel().getServer();
        String name = "fact" + (System.nanoTime() % 100_000_000);
        ServerPlayer player = player(helper, name);
        CommandSourceStack nether =
                server.createCommandSourceStack().withLevel(server.getLevel(Level.NETHER));
        ResourceLocation id = id("command/" + name);
        // A test server can't look names up, so the player is picked as one who is online.
        String who = "@a[name=" + name + "]";
        run(nether, "slop facts set " + id);
        helper.assertTrue(Facts.world(server).get(id).count() == 1, "set");
        run(nether, "slop facts set " + id + " 4");
        helper.assertTrue(Facts.world(server).get(id).count() == 4, "set to a count");
        helper.assertTrue(run(nether, "slop facts list") >= 1, "listed");
        run(nether, "slop facts player " + who + " set " + id + " 2");
        helper.assertTrue(
                Facts.player(server, player.getUUID()).get(id).count() == 2, "the player's");
        helper.assertTrue(run(nether, "slop facts player " + who + " list") == 1, "their list");
        run(nether, "slop facts player " + who + " clear " + id);
        helper.assertTrue(!Facts.player(server, player.getUUID()).happened(id), "cleared");
        helper.assertTrue(Facts.world(server).get(id).count() == 4, "the world's stays");
        run(nether, "slop facts clear " + id);
        helper.assertTrue(!Facts.world(server).happened(id), "cleared");
        server.getPlayerList().remove(player);
        helper.succeed();
    }

    private static int run(CommandSourceStack source, String command)
            throws CommandSyntaxException {
        return source.getServer().getCommands().getDispatcher().execute(command, source);
    }

    static ServerPlayer player(GameTestHelper helper, String name) {
        return player(helper, new GameProfile(UUID.randomUUID(), name));
    }

    static ServerPlayer player(GameTestHelper helper, GameProfile profile) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player =
                new ServerPlayer(
                        helper.getLevel().getServer(),
                        helper.getLevel(),
                        cookie.gameProfile(),
                        cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }
}
