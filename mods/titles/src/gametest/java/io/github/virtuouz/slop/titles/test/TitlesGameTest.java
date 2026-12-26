package io.github.virtuouz.slop.titles.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.titles.api.BarInfo;
import io.github.virtuouz.slop.titles.api.Titles;
import io.github.virtuouz.slop.titles.impl.Kinds;
import io.github.virtuouz.slop.titles.impl.ServerTitles;
import io.github.virtuouz.slop.titles.impl.net.BarMessage;
import io.github.virtuouz.slop.titles.impl.net.ShowMessage;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.impl.networking.RegistrationPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.SwampHutPiece;

public final class TitlesGameTest implements FabricGameTest {
    // Commands find players by name.
    private static final AtomicInteger NUMBER = new AtomicInteger();

    /** A player and everything the server has sent them. */
    private record Listener(ServerPlayer player, EmbeddedChannel channel) {
        static Listener join(GameTestHelper helper, boolean withMod) {
            ServerLevel level = helper.getLevel();
            CommonListenerCookie cookie =
                    CommonListenerCookie.createInitial(
                            new GameProfile(UUID.randomUUID(), "reader" + NUMBER.incrementAndGet()),
                            false);
            ServerPlayer player =
                    new ServerPlayer(
                            level.getServer(),
                            level,
                            cookie.gameProfile(),
                            cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            EmbeddedChannel channel = new EmbeddedChannel(connection);
            level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            if (withMod) {
                player.connection.handleCustomPayload(
                        new ServerboundCustomPayloadPacket(
                                new RegistrationPayload(
                                        RegistrationPayload.REGISTER,
                                        List.of(ShowMessage.TYPE.id(), BarMessage.TYPE.id()))));
            }
            player.moveTo(helper.absolutePos(BlockPos.ZERO).getCenter());
            channel.outboundMessages().clear();
            return new Listener(player, channel);
        }

        <T> List<T> got(Class<T> kind) {
            // During a tick the server keeps its packets back until the end.
            channel.flush();
            channel.runPendingTasks();
            return channel.outboundMessages().stream()
                    .map(packet ->
                            packet instanceof ClientboundCustomPayloadPacket custom
                                    ? custom.payload()
                                    : packet)
                    .filter(kind::isInstance)
                    .map(kind::cast)
                    .toList();
        }

        /** The text above the hotbar. */
        List<String> small() {
            return got(ClientboundSystemChatPacket.class).stream()
                    .filter(ClientboundSystemChatPacket::overlay)
                    .map(packet -> packet.content().getString())
                    .toList();
        }

        void leave() {
            player.connection.onDisconnect(new DisconnectionDetails(Component.literal("left")));
        }
    }

    private static void command(GameTestHelper helper, String command) {
        var server = helper.getLevel().getServer();
        server.getCommands()
                .performPrefixedCommand(
                        server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static void moment(Listener reader) {
        Titles.moment(
                reader.player,
                TestKind.EVENT,
                TestKind.id("comet"),
                Component.literal("Comet"),
                tag -> false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aCommandShowsACard(GameTestHelper helper) {
        Listener reader = Listener.join(helper, true);
        command(
                helper,
                "slop_titles card " + reader.player.getScoreboardName() + " slop_titles_test:card");
        command(
                helper,
                "slop_titles show "
                        + reader.player.getScoreboardName()
                        + " slop_titles:iron/place \"The Chapel\" Beneath the water");
        List<ShowMessage> shown = reader.got(ShowMessage.class);
        helper.assertTrue(shown.size() == 2, "Expected two cards, got " + shown);
        helper.assertTrue(
                shown.getFirst().card().name().orElseThrow().getString().equals("A Card"),
                "The data pack's card is shown");
        helper.assertTrue(
                shown.getLast().card().line().orElseThrow().getString().equals("Beneath the water"),
                "The line of the command is shown");
        reader.leave();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void othersGetTheGamesOwnTitles(GameTestHelper helper) {
        Listener reader = Listener.join(helper, false);
        Titles.show(reader.player, TestKind.id("card"));
        helper.assertTrue(
                reader.got(ClientboundSetTitleTextPacket.class)
                        .getFirst()
                        .text()
                        .getString()
                        .equals("A Card"),
                "The name is the title");
        helper.assertTrue(
                reader.got(ClientboundSetSubtitleTextPacket.class)
                        .getFirst()
                        .text()
                        .getString()
                        .equals("Below it"),
                "The line is the subtitle");
        helper.assertTrue(
                reader.got(CustomPacketPayload.class).isEmpty(), "Nothing unknown is sent");
        reader.leave();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherModsKindHasTriggers(GameTestHelper helper) {
        Listener reader = Listener.join(helper, true);
        moment(reader);
        Titles.moment(
                reader.player,
                TestKind.EVENT,
                TestKind.id("other"),
                Component.literal("Other"),
                tag -> false);
        List<ShowMessage> shown = reader.got(ShowMessage.class);
        helper.assertTrue(shown.size() == 1, "Expected one card, got " + shown);
        helper.assertTrue(
                shown.getFirst()
                        .first()
                        .orElseThrow()
                        .name()
                        .orElseThrow()
                        .getString()
                        .equals("Comet"),
                "The card has the subject's name");
        reader.leave();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void withoutTheModTheFirstTimeIsATitle(GameTestHelper helper) {
        Listener reader = Listener.join(helper, false);
        moment(reader);
        helper.assertTrue(
                reader.got(ClientboundSetTitleTextPacket.class).size() == 1, "A title at first");
        reader.leave();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void brokenFilesAreLeftOut(GameTestHelper helper) {
        helper.assertTrue(
                ServerTitles.cards().containsKey(TestKind.id("card"))
                        && !ServerTitles.cards().containsKey(TestKind.id("broken")),
                "Only the card without a style is missing");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aDescriptionComesBeforeItsBar(GameTestHelper helper) {
        Listener with = Listener.join(helper, true);
        Listener without = Listener.join(helper, false);
        ServerBossEvent bar =
                new ServerBossEvent(
                        Component.literal("Boss"),
                        BossEvent.BossBarColor.RED,
                        BossEvent.BossBarOverlay.PROGRESS);
        BarInfo info = new BarInfo(Optional.empty(), List.of(0.5F), Optional.of(false));
        Titles.describe(bar, info);
        bar.addPlayer(with.player);
        bar.addPlayer(without.player);
        List<Object> sent = with.got(Object.class);
        int told = sent.indexOf(new BarMessage(bar.getId(), info));
        int added =
                sent.indexOf(
                        sent.stream()
                                .filter(ClientboundBossEventPacket.class::isInstance)
                                .findFirst()
                                .orElseThrow());
        helper.assertTrue(told >= 0 && told < added, "It comes first: " + sent);
        helper.assertTrue(without.got(BarMessage.class).isEmpty(), "Others are not told");

        Titles.describe(bar, info);
        helper.assertTrue(with.got(BarMessage.class).size() == 1, "The same isn't sent again");
        Titles.describe(bar, new BarInfo(Optional.empty(), List.of(0.5F), Optional.of(true)));
        helper.assertTrue(with.got(BarMessage.class).size() == 2, "A change is");
        bar.removeAllPlayers();
        with.leave();
        without.leave();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aPlaceIsAnnouncedOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // The test server's own land has no structures, so one is entered by hand.
        ChunkPos chunk = new ChunkPos(helper.absolutePos(BlockPos.ZERO));
        LevelChunk land = level.getChunk(chunk.x, chunk.z);
        Structure hut =
                level.registryAccess()
                        .registryOrThrow(Registries.STRUCTURE)
                        .getOrThrow(BuiltinStructures.SWAMP_HUT);
        SwampHutPiece piece =
                new SwampHutPiece(
                        RandomSource.create(1), chunk.getMinBlockX(), chunk.getMinBlockZ());
        land.setAllStarts(
                Map.of(
                        hut,
                        new StructureStart(hut, chunk, 0, new PiecesContainer(List.of(piece)))));
        land.addReferenceForStructure(hut, chunk.toLong());

        Listener reader = Listener.join(helper, true);
        reader.player.setNoGravity(true);
        reader.player.moveTo(piece.getBoundingBox().getCenter().getCenter());
        helper.runAtTickTime(
                120,
                () -> {
                    List<ShowMessage> shown = reader.got(ShowMessage.class);
                    land.setAllStarts(Map.of());
                    land.setAllReferences(Map.of());
                    reader.leave();
                    helper.assertTrue(
                            shown.size() == 1
                                    && shown.getFirst().kind().equals(Kinds.PLACE)
                                    && shown.getFirst()
                                            .subject()
                                            .equals(BuiltinStructures.SWAMP_HUT.location()),
                            "Expected the hut once, got " + shown);
                    helper.succeed();
                });
    }
}
