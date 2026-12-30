package io.github.virtuouz.slop.testbed.stress;

import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.combat.impl.net.AttackMessage;
import io.github.virtuouz.slop.combat.impl.net.BlockMessage;
import io.github.virtuouz.slop.combat.impl.net.HitsMessage;
import io.github.virtuouz.slop.combat.impl.net.RollMessage;
import io.github.virtuouz.slop.combat.impl.net.SwingReply;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.LongAdder;
import net.fabricmc.fabric.impl.networking.PayloadTypeRegistryImpl;
import net.fabricmc.fabric.impl.networking.RegistrationPayload;
import net.minecraft.network.CompressionEncoder;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketBundleUnpacker;
import net.minecraft.network.PacketEncoder;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundChunkBatchFinishedPacket;
import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundChunkBatchReceivedPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * A player without a game. It joins as a real one does and is ticked by the server, so chunks are
 * loaded and sent for it, and every packet to it is encoded and compressed. It answers what a game
 * has to answer, has every mod's channel, and sends what a game would send to move and to fight
 * with Slop Combat. Nothing is decoded, and there is no real network.
 */
final class FakeClient {
    private static final Perf.Part ENCODING = Perf.part("harness", "encoding packets");

    /** The server's own handling of what the player sends, which a real server does too. */
    private static final Perf.Part HANDLING = Perf.part("minecraft", "player packets");

    /** Bytes after compression, over all clients. */
    static final LongAdder COMPRESSED = new LongAdder();

    /** Packets of each kind, over all clients. */
    static final Map<String, Long> KINDS = new HashMap<>();

    private static final double WALK = 0.2;

    final ServerPlayer player;
    private final EmbeddedChannel channel;
    private final List<Packet<?>> answers = new ArrayList<>();

    /** The chunks the server has sent, which are all a game knows of. */
    private final Set<Long> sent = new HashSet<>();

    private int number;
    private int hitsAt = -1;
    private int hitsNumber;
    private int nextSwing;
    int swings;
    int hits;

    FakeClient(MinecraftServer server, int index, Vec3 at) {
        String name = "stress" + index;
        UUID id = UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(id, name), false);
        player =
                new ServerPlayer(
                        server,
                        server.overworld(),
                        cookie.gameProfile(),
                        ClientInformation.createDefault());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        ProtocolInfo<ClientGamePacketListener> protocol =
                GameProtocols.CLIENTBOUND_TEMPLATE.bind(
                        RegistryFriendlyByteBuf.decorator(server.registryAccess()));
        // Outbound packets pass these from the last to the first.
        channel =
                new EmbeddedChannel(
                        new Sink(),
                        new CompressionEncoder(server.getCompressionThreshold()),
                        new PacketEncoder<>(protocol),
                        new PacketBundleUnpacker(protocol.bundlerInfo()),
                        new Client(),
                        connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        // The server ticks the connections in this list, and with them their players.
        server.getConnection().getConnections().add(connection);
        player.connection.handleCustomPayload(
                new ServerboundCustomPayloadPacket(
                        new RegistrationPayload(RegistrationPayload.REGISTER, channels())));
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(at.x, at.y, at.z);
    }

    /** Every channel a mod sends on. */
    private static List<net.minecraft.resources.ResourceLocation> channels() {
        try {
            Field field = PayloadTypeRegistryImpl.class.getDeclaredField("packetTypes");
            field.setAccessible(true);
            return ((Map<?, ?>) field.get(PayloadTypeRegistryImpl.PLAY_S2C))
                    .keySet().stream()
                            .map(key -> (net.minecraft.resources.ResourceLocation) key)
                            .toList();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Throws away what would go out on the network, after counting it. */
    private static final class Sink extends ChannelOutboundHandlerAdapter {
        @Override
        public void write(ChannelHandlerContext context, Object message, ChannelPromise promise) {
            if (message instanceof ByteBuf bytes) {
                COMPRESSED.add(bytes.readableBytes());
                bytes.release();
            }
            promise.setSuccess();
        }
    }

    /** What the game on the other side would do on seeing a packet. */
    private final class Client extends ChannelOutboundHandlerAdapter {
        @Override
        public void write(ChannelHandlerContext context, Object message, ChannelPromise promise) {
            if (!(message instanceof Packet<?> packet)) {
                // The server's own notes to its pipeline.
                promise.setSuccess();
                return;
            }
            see(packet);
            // The network's threads do this on a real server, so it is kept apart.
            ENCODING.enter();
            try {
                context.write(message, promise);
            } finally {
                ENCODING.exit();
            }
        }
    }

    private void see(Packet<?> packet) {
        if (packet instanceof ClientboundBundlePacket bundle) {
            bundle.subPackets().forEach(this::see);
            return;
        }
        KINDS.merge(packet.type().id().getPath(), 1L, Long::sum);
        if (packet instanceof ClientboundKeepAlivePacket alive) {
            answers.add(new ServerboundKeepAlivePacket(alive.getId()));
        } else if (packet instanceof ClientboundPlayerPositionPacket position) {
            answers.add(new ServerboundAcceptTeleportationPacket(position.getId()));
        } else if (packet instanceof ClientboundLevelChunkWithLightPacket chunk) {
            sent.add(ChunkPos.asLong(chunk.getX(), chunk.getZ()));
        } else if (packet instanceof ClientboundForgetLevelChunkPacket forget) {
            sent.remove(forget.pos().toLong());
        } else if (packet instanceof ClientboundChunkBatchFinishedPacket) {
            answers.add(new ServerboundChunkBatchReceivedPacket(25));
        } else if (packet instanceof ClientboundCustomPayloadPacket custom
                && custom.payload() instanceof SwingReply reply
                && reply.accepted()) {
            Movesets.of(player.registryAccess(), player.getMainHandItem())
                    .ifPresent(found -> {
                        var attacks = found.moveset().light();
                        hitsAt =
                                player.server.getTickCount()
                                        + attacks.get(reply.step() % attacks.size())
                                                .hitTick(reply.length());
                        hitsNumber = reply.number();
                        nextSwing = player.server.getTickCount() + Mth.ceil(reply.length()) + 1;
                    });
        }
    }

    private void answer() {
        List<Packet<?>> due = List.copyOf(answers);
        answers.clear();
        HANDLING.enter();
        try {
            due.forEach(this::handle);
        } finally {
            HANDLING.exit();
        }
    }

    private void handle(Packet<?> packet) {
        if (packet instanceof ServerboundKeepAlivePacket alive) {
            player.connection.handleKeepAlive(alive);
        } else if (packet instanceof ServerboundAcceptTeleportationPacket teleport) {
            player.connection.handleAcceptTeleportPacket(teleport);
        } else if (packet instanceof ServerboundChunkBatchReceivedPacket batch) {
            player.connection.handleChunkBatchReceived(batch);
        }
    }

    private void send(CustomPacketPayload payload) {
        HANDLING.enter();
        try {
            player.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(payload));
        } finally {
            HANDLING.exit();
        }
    }

    private void move(Vec3 to, float yaw, boolean onGround) {
        HANDLING.enter();
        try {
            player.connection.handleMovePlayer(
                    new ServerboundMovePlayerPacket.PosRot(to.x, to.y, to.z, yaw, 0, onGround));
        } finally {
            HANDLING.exit();
        }
    }

    private static float yaw(Vec3 way) {
        return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
    }

    // The harness clears KINDS at the measurement boundary, even for clients in flight.
    static final String COMMAND = "command ";
    private final Outcomes outcomes = new Outcomes(KINDS);

    static final class Outcomes {
        private final Map<String, Long> counts;
        private long lastAction;

        Outcomes(Map<String, Long> counts) {
            this.counts = counts;
        }

        void count(String key) {
            counts.merge(COMMAND + key, 1L, Long::sum);
        }

        // An accepted release can queue. Only the owner's new run proves a start.
        void start(int owner, int entity, boolean joined, long action, String move) {
            if (owner == entity && !joined && action > lastAction) {
                lastAction = action;
                count("graph started " + move);
            }
        }

        void see(int owner, CustomPacketPayload payload) {
            if (payload instanceof CommandReply reply) {
                count(reply.command() + " " + reply.result());
            } else if (payload instanceof RunMessage run) {
                start(owner, run.entity(), run.joined(), run.action(), run.move().toString());
            } else if (payload instanceof SwingReply reply && reply.accepted()) {
                count("legacy started");
            }
        }
    }

    private void watchFight() {
        if (channel.pipeline().get("fight") != null) return;
        channel.pipeline()
                .addLast(
                        "fight",
                        new ChannelOutboundHandlerAdapter() {
                            @Override
                            public void write(
                                    ChannelHandlerContext context,
                                    Object message,
                                    ChannelPromise promise) {
                                if (message instanceof ClientboundCustomPayloadPacket custom) {
                                    outcomes.see(player.getId(), custom.payload());
                                }
                                context.write(message, promise);
                            }
                        });
    }

    private void tap() {
        outcomes.count("graph attempts");
        send(new InputMessage(++number, InputMessage.Kind.PRESS, Steering.NONE.code()));
        send(new InputMessage(++number, InputMessage.Kind.RELEASE, Steering.NONE.code()));
    }

    void fight(Vec3 target, boolean attack) {
        watchFight();
        answer();
        Vec3 here = player.position();
        Vec3 way = target.subtract(here).multiply(1, 0, 1);
        Vec3 to = here.add(way.normalize().scale(Mth.clamp(way.length() - 2.3, -WALK, WALK)));
        move(to, yaw(way), true);
        if (attack) tap();
    }

    /** One tick of going to the nearest enemy and hitting it, or of circling the middle. */
    void fight(Vec3 middle, double radius) {
        watchFight();
        answer();
        if (!player.isAlive()) {
            return;
        }
        int now = player.server.getTickCount();
        LivingEntity enemy = null;
        List<Integer> near = new ArrayList<>();
        double best = 24 * 24;
        for (Mob mob :
                player.level()
                        .getEntitiesOfClass(
                                Mob.class, player.getBoundingBox().inflate(24, 8, 24))) {
            if (!(mob instanceof Enemy) || !mob.isAlive()) {
                continue;
            }
            double distance = mob.distanceToSqr(player);
            if (distance < best) {
                best = distance;
                enemy = mob;
            }
            if (mob.distanceTo(player) < 4 + mob.getBbWidth() / 2 && near.size() < 4) {
                near.add(mob.getId());
            }
        }
        Vec3 here = player.position();
        Vec3 goal =
                enemy != null
                        ? enemy.position()
                        : middle.add(
                                Vec3.directionFromRotation(0, now * 2F + player.getId() * 40F)
                                        .scale(radius));
        Vec3 way = goal.subtract(here).multiply(1, 0, 1);
        double reach = enemy == null ? 0.5 : 2 + enemy.getBbWidth() / 2;
        Vec3 step = way.length() > reach ? way.normalize().scale(WALK) : Vec3.ZERO;
        // Kept on the floor of the arena.
        Vec3 to = here.add(step);
        if (to.subtract(middle).horizontalDistance() > radius + 6) {
            to = here;
        }
        move(new Vec3(to.x, middle.y, to.z), way.lengthSqr() > 0 ? yaw(way) : 0, true);

        if (hitsAt >= 0 && now >= hitsAt) {
            hits += near.size();
            send(new HitsMessage(hitsNumber, near));
            hitsAt = -1;
        }
        if (enemy != null && near.size() > 0 && now >= nextSwing && hitsAt < 0) {
            nextSwing = now + 8;
            swings++;
            if (Weapon.of(player).isPresent()) {
                tap();
            } else {
                outcomes.count("legacy attempts");
                number++;
                HANDLING.enter();
                player.connection.handleAnimate(
                        new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
                HANDLING.exit();
                send(new AttackMessage(number, AttackMessage.LIGHT));
            }
        }
        // Now and then it rolls or holds its guard up for a moment.
        int beat = (now + player.getId() * 7) % 100;
        if (beat == 40) {
            send(new RollMessage(++number, 1, 0));
        } else if (beat == 70) {
            send(new BlockMessage(++number, true));
        } else if (beat == 80) {
            send(new BlockMessage(++number, false));
        }
    }

    /**
     * One tick of flying straight on over land that may not exist yet. Like a game, it waits at the
     * edge of what it has been sent: moving further would make the server generate land while it
     * checks the move.
     */
    void travel(Vec3 direction, double blocksPerTick) {
        answer();
        player.getAbilities().mayfly = true;
        player.getAbilities().flying = true;
        Vec3 to = player.position().add(direction.scale(blocksPerTick));
        ChunkPos chunk = new ChunkPos(Mth.floor(to.x) >> 4, Mth.floor(to.z) >> 4);
        if (!ChunkPos.rangeClosed(chunk, 1).allMatch(near -> sent.contains(near.toLong()))) {
            return;
        }
        int ground =
                player.level()
                        .getHeight(
                                Heightmap.Types.MOTION_BLOCKING, Mth.floor(to.x), Mth.floor(to.z));
        // High above everything, so that no hill is in the way. Climbing faster than this is
        // refused as moving too quickly.
        double height = Math.max(230, ground + 20);
        double y = player.getY() + Mth.clamp(height - player.getY(), -2, 2);
        move(new Vec3(to.x, y, to.z), yaw(direction), false);
    }
}
