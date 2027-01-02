package io.github.virtuouz.slop.combat.impl.move.travel;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.JoinCheck;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply.Result;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage;
import io.github.virtuouz.slop.combat.impl.net.BlockMessage;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiPredicate;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.impl.networking.RegistrationPayload;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class InboxGameTest implements FabricGameTest {
    private static CommonListenerCookie cookie(String name) {
        return CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
    }

    private static ServerboundCustomPayloadPacket registers(ResourceLocation... ids) {
        return new ServerboundCustomPayloadPacket(
                new RegistrationPayload(RegistrationPayload.REGISTER, List.of(ids)));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyTheCurrentEngineCanJoin(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        int current = 28;
        for (int version = 16; version <= current; version++) {
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            EmbeddedChannel channel = new EmbeddedChannel(connection);
            var listener =
                    new ServerConfigurationPacketListenerImpl(
                            server, connection, cookie("engine" + version));
            listener.handleCustomPayload(
                    registers(ResourceLocation.parse("slop_combat:engine_" + version)));
            ServerConfigurationConnectionEvents.CONFIGURE
                    .invoker()
                    .onSendConfiguration(listener, server);
            Object sent = channel.readOutbound();
            if (version < current) {
                helper.assertTrue(
                        sent instanceof ClientboundDisconnectPacket packet
                                && packet.reason()
                                        .getString()
                                        .contains(JoinCheck.TYPE.id().toString()),
                        "Missing upgrade advice: " + sent);
            } else {
                helper.assertTrue(
                        !(sent instanceof ClientboundDisconnectPacket),
                        "Current peer refused: " + sent);
            }
            channel.finishAndReleaseAll();
        }
        helper.succeed();
    }

    private static final class Peer implements AutoCloseable {
        final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        final EmbeddedChannel channel = new EmbeddedChannel(connection);
        final ServerPlayer player;

        Peer(GameTestHelper helper, String name) {
            var level = helper.getLevel();
            var server = level.getServer();
            var info = cookie(name);
            player = new ServerPlayer(server, level, info.gameProfile(), info.clientInformation());
            server.getPlayerList().placeNewPlayer(connection, player, info);
            player.connection.handleCustomPayload(
                    registers(CommandReply.TYPE.id(), SnapshotMessage.TYPE.id()));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            channel.outboundMessages().clear();
        }

        <T> List<T> take(Class<T> type) {
            channel.runPendingTasks();
            List<T> got = new ArrayList<>();
            Object sent;
            while ((sent = channel.readOutbound()) != null) {
                if (sent instanceof ClientboundCustomPayloadPacket packet
                        && type.isInstance(packet.payload())) got.add(type.cast(packet.payload()));
            }
            return got;
        }

        @Override
        public void close() {
            Engine.stop(player);
            player.server.getPlayerList().remove(player);
            channel.finishAndReleaseAll();
        }
    }

    private static InputMessage press(int n) {
        return new InputMessage(n, InputMessage.Kind.PRESS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void guardFirstWinsTheSameTick(GameTestHelper helper) {
        try (Peer peer = new Peer(helper, "guard-tie")) {
            var player = peer.player;
            long before = Sync.life(player).generation;
            player.connection.handleCustomPayload(
                    new ServerboundCustomPayloadPacket(new BlockMessage(1, true)));
            player.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(press(1)));
            var replies = peer.take(CommandReply.class);
            helper.assertTrue(
                    replies.size() == 2
                            && replies.getFirst().result() == Result.ACCEPTED
                            && replies.getLast().result() == Result.REFUSED
                            && replies.getLast().reason().equals("busy")
                            && replies.getLast().received() == replies.getFirst().received()
                            && Sync.life(player).generation == before + 1
                            && Blocks.isUp(player)
                            && Engine.of(player).isEmpty(),
                    "guard lost " + replies);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lastTapPrecedesTheHighCutBuffer(GameTestHelper helper) {
        Peer peer = new Peer(helper, "tap-test");
        peer.player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        for (int z = 1; z < 8; z++)
            helper.setBlock(3, 1, z, net.minecraft.world.level.block.Blocks.STONE);
        var spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 2, 1.5));
        peer.player.teleportTo(helper.getLevel(), spot.x, spot.y, spot.z, 0, 0);
        for (int i = 0; i < 4; i++) {
            int n = i * 2 + 1;
            helper.runAfterDelay(
                    2 + new int[] {0, 13, 21, 23}[i],
                    () -> {
                        peer.player.setOnGround(true);
                        Inbox.read(peer.player, press(n));
                        Inbox.read(
                                peer.player, new InputMessage(n + 1, InputMessage.Kind.RELEASE, 0));
                    });
            // The embedded connection flushes after game tests run for this tick.
            helper.runAfterDelay(
                    4 + new int[] {0, 13, 21, 23}[i],
                    () -> {
                        var replies =
                                peer.take(CommandReply.class).stream()
                                        .filter(reply -> reply.number() >= n)
                                        .toList();
                        helper.assertTrue(
                                replies.size() == 2,
                                "missing tap "
                                        + n
                                        + " "
                                        + replies
                                        + " pending "
                                        + Sync.life(peer.player).box.pending);
                        if (n < 7) {
                            helper.assertTrue(
                                    replies.stream().allMatch(r -> r.result() == Result.ACCEPTED),
                                    "lost tap " + replies);
                        } else {
                            helper.assertTrue(
                                    Engine.of(peer.player).orElseThrow().node().equals("level"),
                                    "wrong cut");
                            helper.assertTrue(
                                    replies.stream().allMatch(r -> r.result() == Result.REFUSED)
                                            && replies.getFirst().reason().equals("outside_window")
                                            && replies.getLast().reason().equals("no_press"),
                                    "wrong reasons " + replies);
                            peer.close();
                            helper.succeed();
                        }
                    });
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twelveFinishesBeforeEleven(GameTestHelper helper) {
        try (Peer peer = new Peer(helper, "receipts")) {
            ServerPlayer player = peer.player;
            List<Runnable> queue = new ArrayList<>();
            List<Integer> ran = new ArrayList<>();
            BiPredicate<ServerPlayer, InputMessage> engine =
                    (who, input) -> ran.add(input.number());
            Inbox.read(player, press(11), engine, queue::add);
            Inbox.read(player, press(12), engine);
            helper.assertTrue(Inbox.answered(player) == 10, "Acknowledged a waiting press");
            queue.getFirst().run();
            queue.getFirst().run();
            var answers = peer.take(CommandReply.class);
            helper.assertTrue(
                    ran.equals(List.of(12, 11)) && Inbox.answered(player) == 12, "Dispatch " + ran);
            helper.assertTrue(
                    answers.size() == 2
                            && answers.getFirst().number() == 12
                            && answers.getFirst().header().acknowledged() == 0
                            && answers.getFirst().header().graphAck() == 10
                            && answers.getLast().number() == 11
                            && answers.getLast().skip() == 1
                            && answers.getLast().header().acknowledged() == 2
                            && answers.getLast().header().graphAck() == 12,
                    "Answers " + answers);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void deferredWorkCannotSurviveASwapOrGuardGeneration(GameTestHelper helper) {
        try (Peer peer = new Peer(helper, "deferred")) {
            ServerPlayer player = peer.player;
            List<Runnable> queue = new ArrayList<>();
            List<Integer> ran = new ArrayList<>();
            BiPredicate<ServerPlayer, InputMessage> engine =
                    (who, input) -> ran.add(input.number());
            Sync.pin(player, "trial-2", "", 0, List.of());
            Inbox.read(player, press(1), engine, queue::add);
            player.getMainHandItem().setDamageValue(2);
            queue.removeFirst().run();
            Inbox.read(player, press(2), engine, queue::add);
            player.getMainHandItem()
                    .set(
                            DataComponents.UNBREAKABLE,
                            new net.minecraft.world.item.component.Unbreakable(true));
            queue.removeFirst().run();
            Inbox.read(player, press(3), engine, queue::add);
            helper.assertTrue(Blocks.raise(player, 1), "Guard failed");
            Blocks.lower(player);
            queue.removeFirst().run();
            var answers = peer.take(CommandReply.class);
            helper.assertTrue(
                    ran.equals(List.of(1))
                            && answers.stream()
                                    .map(CommandReply::result)
                                    .toList()
                                    .equals(
                                            List.of(
                                                    Result.ACCEPTED,
                                                    Result.STALE,
                                                    Result.ACCEPTED,
                                                    Result.STALE)),
                    "Ran " + ran + " replies " + answers);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void legacyDispatchStillUsesTheHandsAtExecution(GameTestHelper helper) {
        try (Peer peer = new Peer(helper, "legacy")) {
            ServerPlayer player = peer.player;
            List<Runnable> queue = new ArrayList<>();
            List<Integer> wear = new ArrayList<>();
            Inbox.read(
                    player,
                    press(1),
                    (who, input) -> wear.add(who.getMainHandItem().getDamageValue()),
                    queue::add);
            ItemStack replacement = new ItemStack(Items.DIAMOND_SWORD);
            replacement.setDamageValue(4);
            player.setItemInHand(InteractionHand.MAIN_HAND, replacement);
            queue.removeFirst().run();
            helper.assertTrue(wear.equals(List.of(4)), "v1 dispatch changed");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void retainedCommandHasOneFinalAnswer(GameTestHelper helper) {
        try (Peer peer = new Peer(helper, "retained")) {
            ServerPlayer player = peer.player;
            Sync.pin(player, "trial-2", "", 0, List.of());
            List<Inbox.Receipt> waiting = new ArrayList<>();
            Inbox.read(player, press(1), (who, input) -> waiting.add(Inbox.retain(who)));
            helper.assertTrue(peer.take(CommandReply.class).isEmpty(), "Premature answer");
            Inbox.complete(player, waiting.getFirst(), Result.SUPERSEDED);
            Inbox.complete(player, waiting.getFirst(), Result.ACCEPTED);
            var answers = peer.take(CommandReply.class);
            helper.assertTrue(
                    answers.size() == 1
                            && answers.getFirst().result() == Result.SUPERSEDED
                            && answers.getFirst().header().acknowledged() == 1,
                    "Answers " + answers);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aTurnAndALateSnapshotAgreeOnTheCurrentVisit(GameTestHelper helper) {
        try (Peer owner = new Peer(helper, "turner");
                Peer viewer = new Peer(helper, "tracker")) {
            ServerPlayer player = owner.player;
            player.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(press(1)));
            player.connection.handleCustomPayload(
                    new ServerboundCustomPayloadPacket(
                            new InputMessage(2, InputMessage.Kind.RELEASE, 0)));
            var run = Engine.of(player).orElseThrow();
            Stand before = Travel.stand(player);
            Stand turned = new Stand(before.feet(), before.yaw() + 40, 5);
            Sync.stood(
                    player,
                    run,
                    new Footing(player.server.getTickCount() + 1, before, turned, true));
            Sync.comes(viewer.player, player);
            Sync.late();
            SnapshotMessage latest = owner.take(SnapshotMessage.class).getLast();
            var tracked = viewer.take(SnapshotMessage.class);
            helper.assertTrue(
                    tracked.contains(latest)
                            && latest.at().equals(turned)
                            && latest.header().revision().equals("v1")
                            && latest.header().visit().visit() == 1
                            && latest.active().orElseThrow().timing().equals(run.timing()),
                    "Owner " + latest + " viewer " + tracked);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aNewViewerGetsTheCurrentGuard(GameTestHelper helper) {
        try (Peer owner = new Peer(helper, "owner");
                Peer viewer = new Peer(helper, "viewer")) {
            owner.player.connection.handleCustomPayload(
                    new ServerboundCustomPayloadPacket(new BlockMessage(1, true)));
            Sync.comes(viewer.player, owner.player);
            Sync.late();
            var snapshots = viewer.take(SnapshotMessage.class);
            helper.assertTrue(
                    snapshots.stream()
                            .anyMatch(s ->
                                    s.entity() == owner.player.getId()
                                            && s.guard() == SnapshotMessage.Guard.WEAPON
                                            && s.active().isEmpty()),
                    "Guard " + snapshots);
            helper.assertTrue(
                    owner.take(CommandReply.class).stream()
                            .anyMatch(r ->
                                    r.command() == CommandReply.Command.GUARD_UP
                                            && r.result() == Result.ACCEPTED),
                    "Missing guard reply");
        }
        helper.succeed();
    }
}
