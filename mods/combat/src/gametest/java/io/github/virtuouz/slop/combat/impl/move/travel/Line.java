package io.github.virtuouz.slop.combat.impl.move.travel;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.engine.Wish;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import io.github.virtuouz.slop.combat.impl.move.net.EndMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.IntFunction;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.impl.networking.RegistrationPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundChunkBatchFinishedPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundChunkBatchReceivedPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A player on the server and, at the other end of a slow line, a body that does what their own game
 * would do: it predicts with the real {@link Prediction} and sends the real packets. Both ends run
 * in one server, a tick at a time, so a delay is exact and a test never depends on the computer.
 */
final class Line {
    static final ResourceLocation MOVE = ResourceLocation.parse("slop_combat_test:stride");

    /** What a player's game shows of others is this much older than the line alone makes it. */
    private static final int SMOOTHED = 3;

    private static final List<Line> LINES = new ArrayList<>();

    static {
        // Between two ticks, when a real server handles what players sent.
        ResourceLocation wire = ResourceLocation.parse("slop_combat_test:wire");
        ResourceLocation after = ResourceLocation.parse("slop_combat:after_moves");
        ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, after);
        ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(after, wire);
        ServerTickEvents.END_SERVER_TICK.register(
                wire, server -> List.copyOf(LINES).forEach(Line::tick));
    }

    /** What the player does in a tick of their own game. */
    interface Script {
        void play(Line line, int tick);
    }

    private record Sent(long arrives, Object message) {}

    /** The player's body in their own game. */
    static final class Twin extends Player {
        Twin(Level level, GameProfile profile) {
            super(level, BlockPos.ZERO, 0, profile);
        }

        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        public boolean isCreative() {
            return false;
        }

        void wades() {
            updateInWaterStateAndDoFluidPushing();
        }
    }

    private final class Hero implements Fighter {
        int action;
        Run over;

        @Override
        public LivingEntity body() {
            return player;
        }

        @Override
        public boolean able(Run run) {
            return true;
        }

        @Override
        public boolean aims(Entity target) {
            return false;
        }

        @Override
        public boolean strike(Run run, Graph.Blow blow, Contact contact, Entity victim) {
            return false;
        }

        @Override
        public void over(Run run, End end) {
            action = run.action();
            over = end == End.DONE ? run : null;
            ends.add(end);
        }

        /** Stands in for the engine's part, by its rules. */
        boolean input(ServerPlayer from, InputMessage message) {
            if (message.kind() != InputMessage.Kind.PRESS) {
                return false;
            }
            Steering held = Steering.of(message.held());
            if (Engine.of(player).isPresent()) {
                return Engine.press(player, Graph.Input.LIGHT, held);
            }
            Run next =
                    over == null
                            ? null
                            : Rules.link(over, Graph.Input.LIGHT, held, server()).orElse(null);
            return next != null
                    ? Engine.start(this, next)
                    : Engine.start(this, action + 1, ask(held)).isPresent();
        }
    }

    final ServerPlayer player;
    final Twin twin;
    final Prediction own;
    final Hero hero = new Hero();

    /** Who answers the presses: a stand-in by the engine's rules, or the engine itself. */
    BiPredicate<ServerPlayer, InputMessage> engine = hero::input;

    final List<End> ends = new ArrayList<>();
    final List<RunMessage> runs = new ArrayList<>();

    /** Somebody else, and when the player's game first showed a move of theirs. */
    int watched = -1;

    final RunClock watching = new RunClock();

    long heard = -1;

    /** What they heard of the moves of others. */
    final List<RunMessage> around = new ArrayList<>();

    final List<EndMessage> over = new ArrayList<>();

    /** The bodies that have come into this player's view. */
    final Set<Integer> shown = new HashSet<>();

    private final EmbeddedChannel channel;
    private final Connection connection;
    private final int delay;
    // Every so often the line stands still for a while, and then all comes at once.
    final Random stalls;
    private long stalled;
    private final Script script;
    private final Deque<Sent> up = new ArrayDeque<>();
    private final Deque<Sent> down = new ArrayDeque<>();
    private final Deque<List<AABB>> seen = new ArrayDeque<>();
    private final Deque<List<Crowd.Body>> seenBodies = new ArrayDeque<>();

    /** Whether their game turns the look with a move that turns to whom it passed. */
    boolean turnsLook = true;

    private long clock = 1000;
    private int tick;
    private int number;
    private Vec3 sentAt;
    private float sentYaw;
    private boolean sentGround;

    /** The others, as the server has them. */
    List<? extends Entity> others = List.of();

    /** What else happens in the world, once a tick. */
    Runnable world = () -> {};

    /** Whether their game sends no word of where they are. */
    boolean mute;

    boolean predictOnly;

    private final List<EndMessage> refused = new ArrayList<>();
    private boolean paused;
    boolean leaps;
    ResourceLocation move = MOVE;
    Vec3 keys = Vec3.ZERO;

    // What is measured.
    double greatest;
    double quickest;
    int corrections;
    final List<Double> mended = new ArrayList<>();
    int teleports;
    final List<Vec3> way = new ArrayList<>();
    final List<Vec3> real = new ArrayList<>();

    /**
     * @param delay ticks there and back
     * @param uneven whether messages also come late and in bunches
     */
    Line(GameTestHelper helper, Vec3 at, int delay, boolean uneven, Script script) {
        this(helper, at, delay, uneven ? new Random(482 + delay) : null, script);
    }

    Line(GameTestHelper helper, Vec3 at, int delay, Random stalls, Script script) {
        this.delay = delay;
        this.script = script;
        this.stalls = stalls;
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "line-test"), false);
        player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        connection = new Connection(PacketFlow.SERVERBOUND);
        channel = new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        level.getServer().getConnection().getConnections().add(connection);
        player.connection.handleCustomPayload(
                new ServerboundCustomPayloadPacket(
                        new RegistrationPayload(
                                RegistrationPayload.REGISTER,
                                List.of(
                                        RunMessage.TYPE.id(),
                                        EndMessage.TYPE.id(),
                                        ContactMessage.TYPE.id()))));
        latency(player, delay * 50);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(at);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        player.setOnGround(true);
        answerTeleports();
        teleports = 0;
        channel.outboundMessages().clear();
        twin = new Twin(level, cookie.gameProfile());
        twin.setId(player.getId());
        twin.moveTo(spot.x, spot.y, spot.z, 0, 0);
        twin.setOnGround(true);
        twin.setDeltaMovement(0, Stride.STANDING, 0);
        sentAt = spot;
        sentGround = true;
        own =
                new Prediction(
                        twin,
                        new Crowd() {
                            @Override
                            public List<AABB> near(AABB area, boolean landing) {
                                return seenNow().stream().filter(area::intersects).toList();
                            }

                            @Override
                            public List<Crowd.Body> bodies(AABB area) {
                                List<Crowd.Body> now =
                                        seenBodies.isEmpty() ? List.of() : seenBodies.peekFirst();
                                return now.stream()
                                        .filter(other -> area.intersects(other.box()))
                                        .toList();
                            }
                        },
                        id -> MoveData.plan(level.registryAccess(), id),
                        clock);
        LINES.add(this);
    }

    static void latency(ServerPlayer player, int milliseconds) {
        try {
            var field = ServerCommonPacketListenerImpl.class.getDeclaredField("latency");
            field.setAccessible(true);
            field.setInt(player.connection, milliseconds);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    Ask ask(Steering held) {
        Graph.From from = leaps ? Graph.From.SPRINT : Graph.From.GROUND;
        return new Ask(move, 1, 1, 1, false, Set.of(from), held);
    }

    /**
     * Whether the player has the chunks around a place by now. The game shows a body when it
     * appears or changes its section, and a chunk that comes after that doesn't bring it.
     */
    boolean sees(Vec3 place) {
        ChunkPos chunk = new ChunkPos(BlockPos.containing(place));
        return ChunkPos.rangeClosed(chunk, 1)
                .allMatch(near ->
                        player.getChunkTrackingView().contains(near)
                                && !player.connection.chunkSender.isPending(near.toLong()));
    }

    /** The time in their own game. */
    long now() {
        return clock;
    }

    long server() {
        return player.server.getTickCount();
    }

    List<AABB> seenNow() {
        return seen.isEmpty() ? List.of() : seen.peekFirst();
    }

    /** The player clicks. */
    void press() {
        Steering held = Steering.of(keys.z, keys.x);
        InputMessage message = new InputMessage(++number, InputMessage.Kind.PRESS, held.code());
        send(message);
        own.press(Graph.Input.LIGHT, held, number, 0, () -> Optional.of(ask(held)));
    }

    /** The player clicks with a weapon in the hand, and the real engine answers. */
    void steer(Steering held) {
        send(new InputMessage(++number, InputMessage.Kind.STEER, held.code()));
        own.steer(held);
    }

    void tap() {
        tap(Steering.NONE);
    }

    void tap(Steering held) {
        send(new InputMessage(++number, InputMessage.Kind.PRESS, held.code()));
        own.press(
                Graph.Input.LIGHT,
                held,
                number,
                0,
                () -> Wish.of(twin, Graph.Input.LIGHT, held, false, false));
    }

    /** The player presses the key of an ability that has this move. */
    void ability(int slot, boolean woven, ResourceLocation move) {
        send(new InputMessage(++number, InputMessage.Kind.ABILITY, Steering.NONE.code(), slot));
        own.ability(
                woven, false, number, 0, () -> Wish.of(twin, move, Steering.NONE, false, false));
    }

    private final RunClock observer = new RunClock();
    Run observed;
    private boolean snapshots;

    void snapshots() {
        snapshots = true;
        player.connection.handleCustomPayload(
                new ServerboundCustomPayloadPacket(
                        new RegistrationPayload(
                                RegistrationPayload.REGISTER,
                                List.of(SnapshotMessage.TYPE.id(), CommandReply.TYPE.id()))));
    }

    void send(Object message) {
        up.add(new Sent(server() + (delay + 1) / 2, message));
    }

    private boolean stands() {
        if (stalls == null) {
            return false;
        }
        if (server() >= stalled && stalls.nextInt(12) == 0) {
            stalled = server() + 2 + stalls.nextInt(4);
        }
        return server() < stalled;
    }

    private void tick() {
        alive();
        if (paused) {
            return;
        }
        world.run();
        seen.addLast(others.stream().map(Entity::getBoundingBox).toList());
        seenBodies.addLast(
                others.stream()
                        .map(other ->
                                new Crowd.Body(
                                        other.getId(),
                                        other.getBoundingBox(),
                                        io.github.virtuouz.slop.combat.impl.Steps.foe(
                                                player, other)))
                        .toList());
        while (seen.size() > delay / 2 + SMOOTHED + 1) {
            seen.removeFirst();
            seenBodies.removeFirst();
        }
        listen();
        boolean stands = stands();
        if (!stands) {
            deliver(down, this::hears);
        }
        play();
        if (!stands) {
            deliver(up, this::arrives);
        }
        real.add(player.position());
    }

    /**
     * Answers when the server asks whether they are still there, as their game does. The server
     * counts real seconds for that, not ticks: without an answer it puts a player out after half a
     * minute, which a test can take on a busy computer.
     */
    private void alive() {
        channel.runPendingTasks();
        channel.outboundMessages().removeIf(this::alive);
    }

    private boolean alive(Object message) {
        if (!(message instanceof ClientboundKeepAlivePacket asked)) {
            return false;
        }
        // The answer is also how the server measures the line, in real time. A test's delay stays
        // as it was, whether the line or the test itself has set it.
        int was = player.connection.latency();
        player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(asked.getId()));
        latency(player, was);
        return true;
    }

    /** From now on nobody plays at the other end, and only {@link #drain} listens. */
    void pause() {
        paused = true;
    }

    /** What has come since, by kind: bodies that come into view, and runs. */
    List<String> drain() {
        channel.runPendingTasks();
        answerTeleports();
        List<String> order = new ArrayList<>();
        Object message;
        while ((message = channel.readOutbound()) != null) {
            order(message, order);
        }
        return order;
    }

    private void order(Object message, List<String> order) {
        if (alive(message)) {
            return;
        }
        if (message instanceof BundlePacket<?> bundle) {
            bundle.subPackets().forEach(part -> order(part, order));
        } else if (message instanceof ClientboundAddEntityPacket body) {
            order.add("body " + body.getId());
        } else if (message instanceof ClientboundChunkBatchFinishedPacket) {
            player.connection.handleChunkBatchReceived(new ServerboundChunkBatchReceivedPacket(64));
        } else if (message instanceof ClientboundCustomPayloadPacket packet
                && packet.payload() instanceof RunMessage run) {
            order.add("run " + run.entity());
            runs.add(run);
        }
    }

    /** The ends that the server has told of by now. */
    List<EndMessage> ended() {
        listen();
        return List.copyOf(refused);
    }

    double nearestHere = 10;
    double nearestThere = 10;

    /**
     * The last distance in their own game, and for how many ticks in a row two bodies overlapped.
     */
    double lastThere = 10;

    int longest;
    private int overlaps;

    void nearest(double here, double there) {
        nearestHere = Math.min(nearestHere, here);
        nearestThere = Math.min(nearestThere, there);
        lastThere = there;
        overlaps = there < 0 ? overlaps + 1 : 0;
        longest = Math.max(longest, overlaps);
    }

    private void deliver(Deque<Sent> line, java.util.function.Consumer<Object> to) {
        while (!line.isEmpty() && line.peekFirst().arrives <= server()) {
            to.accept(line.removeFirst().message);
        }
    }

    private void answerTeleports() {
        channel.runPendingTasks();
        for (Object message : List.copyOf(channel.outboundMessages())) {
            if (message instanceof ClientboundPlayerPositionPacket packet) {
                player.connection.handleAcceptTeleportPacket(
                        new ServerboundAcceptTeleportationPacket(packet.getId()));
            }
        }
    }

    /** Takes what the server sent in this tick. */
    private void listen() {
        channel.runPendingTasks();
        Object message;
        while ((message = channel.readOutbound()) != null) {
            take(message);
        }
    }

    private void take(Object message) {
        if (alive(message)) {
            return;
        }
        if (message instanceof BundlePacket<?> bundle) {
            bundle.subPackets().forEach(this::take);
        } else if (message instanceof ClientboundChunkBatchFinishedPacket) {
            // Without an answer no more chunks come, and nobody in them is shown.
            player.connection.handleChunkBatchReceived(new ServerboundChunkBatchReceivedPacket(64));
        } else if (message instanceof ClientboundAddEntityPacket body) {
            shown.add(body.getId());
        } else if (message instanceof ClientboundPlayerPositionPacket) {
            teleports++;
            down.add(new Sent(server() + delay / 2, message));
        } else if (message instanceof ClientboundSetEntityMotionPacket motion
                && motion.getId() == player.getId()) {
            down.add(new Sent(server() + delay / 2, message));
        } else if (message instanceof ClientboundCustomPayloadPacket packet) {
            CustomPacketPayload payload = packet.payload();
            if (payload instanceof RunMessage run) {
                (run.entity() == player.getId() ? runs : around).add(run);
            } else if (payload instanceof EndMessage end) {
                (end.entity() == player.getId() ? refused : over).add(end);
            }
            if (!predictOnly) down.add(new Sent(server() + delay / 2, payload));
        }
    }

    /** The player's game hears from the server. */
    private void hears(Object message) {
        Vec3 before = own.difference();
        switch (message) {
            case SnapshotMessage state when snapshots && state.entity() == watched ->
                    watching.accept(state);
            case SnapshotMessage state when snapshots && state.entity() == player.getId() -> {
                if (observer.accept(state)) {
                    observed =
                            observer.display(
                                            id -> MoveData.plan(player.registryAccess(), id), clock)
                                    .orElse(null);
                }
                own.told(state);
            }
            case CommandReply reply when snapshots -> own.told(reply);
            case RunMessage run when run.entity() == player.getId() -> {
                if (snapshots) own.place(run);
                else own.told(run);
            }
            case EndMessage end when end.entity() == player.getId() -> own.told(end);
            case ContactMessage met -> own.met(met.contact(), met.hurt());
            case ClientboundSetEntityMotionPacket motion -> {
                twin.lerpMotion(motion.getXa(), motion.getYa(), motion.getZa());
                own.pushed();
            }
            case ClientboundPlayerPositionPacket packet -> {
                twin.setPos(packet.getX(), packet.getY(), packet.getZ());
                own.pushed();
                send(new ServerboundAcceptTeleportationPacket(packet.getId()));
            }
            case RunMessage run when run.entity() == watched && heard < 0 -> heard = clock;
            default -> {}
        }
        double now = own.difference().length();
        if (now > 0.01 && own.difference().distanceTo(before) > 0.01) {
            corrections++;
            mended.add(now);
            greatest = Math.max(greatest, now);
        }
    }

    /** One tick of the player's game. */
    private void play() {
        script.play(this, tick++);
        twin.wades();
        double before = own.difference().length();
        if (!own.travel()) {
            twin.travel(keys);
        }
        quickest = Math.max(quickest, before - own.difference().length());
        if (!mute) {
            sendPosition();
        }
        own.tick(++clock);
        if (turnsLook && own.faced() != 0) {
            // As their game does it, see LookTurn: the look goes with the move.
            twin.setYRot(twin.getYRot() + (float) own.faced());
        }
        way.add(twin.position());
    }

    // As the game does it.
    private void sendPosition() {
        Vec3 at = twin.position();
        boolean moved = at.distanceToSqr(sentAt) > 4.0E-8;
        boolean turned = twin.getYRot() != sentYaw;
        boolean ground = twin.onGround();
        if (moved && turned) {
            send(
                    new ServerboundMovePlayerPacket.PosRot(
                            at.x, at.y, at.z, twin.getYRot(), 0, ground));
        } else if (moved) {
            send(new ServerboundMovePlayerPacket.Pos(at.x, at.y, at.z, ground));
        } else if (turned) {
            send(new ServerboundMovePlayerPacket.Rot(twin.getYRot(), 0, ground));
        } else if (ground != sentGround) {
            send(new ServerboundMovePlayerPacket.StatusOnly(ground));
        }
        sentAt = moved ? at : sentAt;
        sentYaw = twin.getYRot();
        sentGround = ground;
    }

    private void arrives(Object message) {
        switch (message) {
            case InputMessage input -> Inbox.read(player, input, engine);
            case ServerboundMovePlayerPacket packet -> player.connection.handleMovePlayer(packet);
            case ServerboundAcceptTeleportationPacket packet ->
                    player.connection.handleAcceptTeleportPacket(packet);
            default -> throw new IllegalArgumentException("" + message);
        }
    }

    double apart() {
        return twin.position().distanceTo(player.position());
    }

    void close() {
        LINES.remove(this);
        Engine.stop(player);
        player.server.getConnection().getConnections().remove(connection);
        player.server.getPlayerList().remove(player);
    }

    /** Plays the whole phrase, with a click as soon as one counts. */
    static Script phrase(IntFunction<Vec3> keys) {
        return (line, tick) -> {
            line.keys = keys.apply(tick);
            Run run = line.own.run();
            boolean first = run == null && tick == 5;
            if (first
                    || run != null
                            && !run.part().links().isEmpty()
                            && line.clock == Math.ceil(Rules.open(run)) + 1) {
                line.press();
            }
        };
    }
}
