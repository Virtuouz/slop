package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.Steps;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Profile.Posture;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.combat.mixin.MovePacketAccessor;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A player's steps on the server. While one lasts, the server moves the body by itself. What the
 * player's game says of its place is only noted, as it went the same way a moment ago. When the
 * step is over, their game's word counts again, except where something held the step up here and
 * not there: then it is told where it should be.
 *
 * <p>A line that stood still for a moment brings a press late, and everything after it early: the
 * move here is behind the one in the player's game, though their words now come in time. As long as
 * the move lasts, those words wait for as many ticks ({@link #lead}), so that each is heard at the
 * tick of the move at which it was sent.
 */
public final class Walk {
    /** So far apart two places count as the same. */
    static final double NEAR = 0.1;

    /** So many ticks without a word, and the last one counts: their game stopped earlier. */
    private static final int SILENT = 6;

    /** So many ticks, and those a message takes, their game has to come back to the right place. */
    private static final int PATIENCE = 16;

    /** So many, and those a message takes, until they are told once more. */
    private static final int AGAIN = 8;

    private static final int MOST_PING = 10;

    /** Longer than this no word waits, and more of them than so many don't either. */
    private static final int MOST_LEAD = 6;

    private static final int MOST_WAITING = 64;

    /** So long after a move they are told where the body is, as long as they stand elsewhere. */
    private static final int INSISTS = 60;

    /** So many of the last places are kept, to know an older word that comes late. */
    private static final int KEPT = 20;

    // A hurt body has this many ticks left of it in the tick after, or more.
    private static final int JUST_HURT = 9;

    private static final Map<UUID, Walk> WALKS = new HashMap<>();
    // The last tick that the engine is through with.
    private static long done;

    private final ServerPlayer player;
    @Nullable private Run run;
    // The last one, also when it is over.
    @Nullable private Run last;
    private double yaw;
    // The step that lasts or lasted just now, until both sides agree again.
    @Nullable private Stride stride;
    private long carriedAt = Long.MIN_VALUE / 2;
    private long ranAt = Long.MIN_VALUE / 2;
    private long toldAt = Long.MIN_VALUE / 2;
    private final Deque<Vec3> way = new ArrayDeque<>();
    // Where their game says that the body is, and said last at all.
    @Nullable private Vec3 claim;
    @Nullable private Vec3 heard;
    // Where their game has the body and it can't be, and since when they said nothing else.
    @Nullable private Vec3 refused;
    private long refusedAt;

    /** What waits for its tick: a word about the place, or a press. */
    private record Waiting(long due, Runnable word) {}

    private final Deque<Waiting> waiting = new ArrayDeque<>();
    // How many ticks their move is ahead of the one here.
    private int lead;
    private long began;
    private int first;
    private long lastWord = Long.MIN_VALUE / 2;
    private long wordBefore = Long.MIN_VALUE / 2;
    private boolean released;
    private boolean fresh;
    // The start of the node whose step is off since something else moved the body.
    private double pushed = Double.NaN;

    private double trimStart = Double.NaN;
    private double scale;
    private double entryRise;
    private double speed;
    private final Stride.Hang hang = new Stride.Hang();

    public static void hang(ServerPlayer player, Run run) {
        of(player).hang.start(run, player.server.getTickCount());
        Sync.trace(player, run, -1, true, "hang", player.server.getTickCount());
    }

    // Keep the actual drop through the landing blow, even after vanilla resets fallDistance.
    private double peak;
    private double drop;
    @Nullable private Descent descent;
    private double lost;
    private boolean protectedFall;
    private boolean knockedOut;

    // A sweep can meet the target before the feet finish this slice.
    private record Descent(double start, double end, double blocks) {
        double remaining(double time) {
            return time >= start && time < end ? blocks * ((end - time) / (end - start)) : 0;
        }
    }

    private void launch() {
        if (protectedFall) return;
        drop = player.fallDistance;
        peak = player.getY() + drop;
        descent = null;
        protectedFall = true;
    }

    private void releaseFall() {
        if (protectedFall) player.resetFallDistance();
        protectedFall = false;
    }

    public static void fall(ServerPlayer player, boolean ground) {
        Walk walk = WALKS.get(player.getUUID());
        if (walk == null || walk.player != player) return;
        if (!walk.knockedOut && !walk.protectedFall) return;
        // Ground bits in arriving packets may be ahead of the server's feet.
        boolean landed = ground && Rules.Movement.floor(player);
        if (landed) walk.knockedOut = false;
        if (!walk.protectedFall) return;
        walk.peak = Math.max(walk.peak, player.getY());
        walk.drop = walk.peak - player.getY();
        if (ground) player.resetFallDistance();
        if (landed) walk.protectedFall = false;
    }

    public static double multiplier(LivingEntity body, Run run, double time) {
        var bonus = run.part().stride().fallBonus();
        if (bonus.isEmpty()) return 1;
        Walk walk = WALKS.get(body.getUUID());
        if (walk == null
                || walk.player != body
                || walk.run == null
                || walk.run.action() != run.action()) return 1;
        double remaining = walk.descent == null ? 0 : walk.descent.remaining(time);
        return bonus.get().multiplier(walk.drop - remaining);
    }

    public static boolean knockedOut(ServerPlayer player, float damage) {
        Walk walk = WALKS.get(player.getUUID());
        if (walk == null
                || walk.player != player
                || walk.run == null
                || Rules.Movement.floor(player)
                || walk.run.dodge() != null) return false;
        walk.lost += damage;
        walk.knockedOut = walk.lost >= walk.run.part().stride().knockout();
        return walk.knockedOut;
    }

    public static boolean fallingOut(ServerPlayer player) {
        Walk walk = WALKS.get(player.getUUID());
        return walk != null && walk.player == player && walk.knockedOut && !player.onGround();
    }

    private long jumpAt = Long.MIN_VALUE;

    /** Only the swing that took the offer can spend it. */
    public static void trim(ServerPlayer player, Run move, double factor) {
        Walk walk = of(player);
        walk.trimStart = move.start();
        walk.scale = factor;
    }

    private Walk(ServerPlayer player) {
        this.player = player;
    }

    static Walk of(ServerPlayer player) {
        Walk walk = WALKS.get(player.getUUID());
        if (walk == null || walk.player != player) {
            walk = new Walk(player);
            WALKS.put(player.getUUID(), walk);
        }
        return walk;
    }

    void runs(Run now) {
        if (run == null) {
            lead = 0;
            began = done;
            first = 0;
        }
        // A rotation-only packet during a step can zero vanilla's last movement.
        if (Rules.trial(now) && (run == null || run.start() != now.start())) {
            entryRise = player.getKnownMovement().y;
        }
        if (run == null || run.start() != now.start()) {
            speed = Travel.speed(now, player.isSprinting(), player.getKnownMovement());
        }
        if (run == null || run.action() != now.action()) {
            lost = 0;
            drop = 0;
            knockedOut = false;
            releaseFall();
        }
        if (run == null || run.start() != now.start()) {
            boolean aerial =
                    now.part().stride().fallBonus().isPresent()
                            || now.way() >= 0
                                    && now.plan().graph().ways().get(now.way()).from().orElse(null)
                                            == Graph.From.AIR
                            || Rules.trial(now)
                                    && now.dodge() == null
                                    && !now.part().blows().isEmpty();
            if (aerial && !Rules.Movement.floor(player)) launch();
            else if (!now.airStep() && now.part().flight().isEmpty()) releaseFall();
        }
        if (now.start() != trimStart) trimStart = Double.NaN;
        run = now;
        last = now;
    }

    private Tumble tumble;

    public static @Nullable Posture recovering(ServerPlayer player) {
        Walk walk = WALKS.get(player.getUUID());
        return walk == null || walk.player != player || walk.tumble == null
                ? null
                : walk.tumble.posture();
    }

    void rests() {
        rests(false);
    }

    Tumble.Release rests(boolean interrupted) {
        var release =
                !interrupted
                                || stride == null
                                || run == null
                                || !Steps.may(player)
                                || Rules.Movement.floor(player)
                                || carriedAt < done
                        ? null
                        : stride.release(run);
        if (release != null) {
            tumble = new Tumble(release, player);
            settle();
            waiting.clear();
            refused = null;
        }
        jumpAt = Long.MIN_VALUE;
        trimStart = Double.NaN;
        releaseFall();
        run = null;
        ranAt = done;
        return release;
    }

    /** One tick of the body in a move. */
    void go(Run now, Stand before, long tick) {
        go(now, before, tick, Travel.since(now, tick), tick, false);
    }

    Vec3 go(Run now, Stand before, long tick, double start, double end, boolean split) {
        runs(now);
        HammerStep.enter(player, now);
        yaw = before.yaw();
        if (!split || start == tick - 1 || start == now.start()) Past.look(player, tick);
        boolean hitInAir = player.hurtTime > 0 && !Rules.Movement.floor(player);
        if (awaits() || !hitInAir && (player.hurtMarked || player.hurtTime >= JUST_HURT)) {
            pushed = now.start();
        }
        boolean first = !split || carriedAt != tick;
        boolean leaps =
                split
                        ? now.part().flight().filter(f -> now.time(f.launch()) < end).isPresent()
                        : Stride.leaps(now, tick);
        Vec3 wanted = Travel.gone(now, start, end, before.yaw(), speed);
        boolean hanging = hang.holds(now, tick);
        if (!carries(tick)
                || (split
                        && !leaps
                        && !hanging
                        && !Stride.lifting(now, start, end)
                        && !Stride.falling(now, start)
                        && wanted.lengthSqr() == 0)) {
            return Vec3.ZERO;
        }
        if (split && now.start() == trimStart) wanted = wanted.multiply(scale, 1, scale);
        boolean takeoff =
                first
                        && jumpAt == tick
                        && !now.airStep()
                        && !leaps
                        && !player.level()
                                .noCollision(player, player.getBoundingBox().move(0, -1e-4, 0));
        jumpAt = Long.MIN_VALUE;
        if (takeoff) player.jumpFromGround();
        if (takeoff || stride == null || (first && carriedAt != tick - 1)) {
            double fall = Stride.STANDING;
            if (takeoff) {
                fall = player.getDeltaMovement().y;
            } else if (!player.onGround()) {
                fall =
                        Stride.falls(
                                player,
                                split && Rules.trial(now) && start == now.start()
                                        ? entryRise
                                        : player.getKnownMovement().y);
            }
            stride = new Stride(player, Crowd.of(player), fall);
            way.clear();
            way.add(player.position());
        }
        Vec3 from = player.position();
        if (leaps || Stride.lifting(now, start, end)) launch();
        Vec3 requested = stride.go(now, before, tick, wanted, leaps, first && !hanging, start, end);
        carriedAt = tick;
        Vec3 at = player.position();
        if (protectedFall && at.y < from.y) descent = new Descent(start, end, from.y - at.y);
        // A hit sends server velocity. Do not bank gravity during a drawn hang.
        if (protectedFall
                && !player.onGround()
                && at.y == from.y
                && Stride.lifting(now, start, end)) {
            var velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.x, 0, velocity.z);
        }
        way.add(at);
        if (!split || end == tick) measure(now, tick);
        if (way.size() > KEPT) {
            way.removeFirst();
        }
        moved();
        if (leaps) fall(player, player.onGround());
        else {
            player.doCheckFallDamage(
                    at.x - from.x, at.y - from.y, at.z - from.z, player.onGround());
        }
        boolean ends = !carries(tick + 1);
        if (ends && now.airStep()) {
            // Silence after touchdown must not settle back to a midair sample either.
            claim = at;
            fresh = false;
        }
        if (hanging && end == tick || split && now.start() == trimStart && end == tick) {
            // The owner knows the drawn step, but only the server sees the offer.
            correct(tick, true);
        } else if (stride.cut() && claim != null && !near(stride.toward(claim), claim)) {
            correct(tick, ends);
        }
        return requested;
    }

    /** Finds out by the step itself how far their move is ahead. */
    private void measure(Run now, long tick) {
        if (!fresh || claim == null || stride.cut()) {
            return;
        }
        fresh = false;
        for (int i = 0; i <= MOST_LEAD; i++) {
            if (lead + i <= MOST_LEAD && fits(now, tick, tick + i)) {
                lead += i;
                return;
            }
            if (i <= lead && tick - i >= now.start() && fits(now, tick, tick - i)) {
                lead -= i;
                return;
            }
        }
    }

    private boolean fits(Run now, long tick, long then) {
        Vec3 more = Travel.gone(now, tick, then, yaw, speed);
        if (now.airStep()) return near(player.position().add(more), claim);
        return near(player.position().add(more).multiply(1, 0, 1), claim.multiply(1, 0, 1));
    }

    /** The game reckons from where it knows the body. Otherwise it would put it back. */
    private void moved() {
        player.serverLevel().getChunkSource().move(player);
        if (player.connection != null) {
            player.connection.resetPosition();
        }
    }

    private boolean carries(long tick) {
        return run != null
                && run.start() != pushed
                && Steps.may(player)
                && (Stride.carries(run, tick) || hang.holds(run, tick));
    }

    /** Whether the player was put somewhere and their game hasn't said yet that it knows. */
    private boolean awaits() {
        return player.connection != null
                && ((MovePacketAccessor) player.connection).slop_combat$awaits() != null;
    }

    private static boolean near(Vec3 a, Vec3 b) {
        return a.distanceToSqr(b) <= NEAR * NEAR;
    }

    /** What the server makes of a player's word about their place. */
    public static ServerboundMovePlayerPacket hears(
            ServerPlayer player, ServerboundMovePlayerPacket packet) {
        Walk walk = WALKS.get(player.getUUID());
        if (walk == null || walk.player != player || walk.awaits() || !sane(packet)) {
            // The game itself deals with those that make no sense.
            return packet;
        }
        if (walk.tumble != null) return walk.rotation(packet);
        if (!walk.released && walk.waits(packet)) {
            return new ServerboundMovePlayerPacket.StatusOnly(player.onGround());
        }
        // A rider's game sends how the mount moves in place of where they are, 999 blocks down.
        if (!packet.hasPosition() || player.isPassenger()) {
            return packet;
        }
        Vec3 at = new Vec3(packet.getX(0), packet.getY(0), packet.getZ(0));
        walk.heard = at;
        return walk.hears(at, packet);
    }

    private static boolean sane(ServerboundMovePlayerPacket packet) {
        double length = new Vec3(packet.getX(0), packet.getY(0), packet.getZ(0)).lengthSqr();
        return Double.isFinite(length)
                && Float.isFinite(packet.getYRot(0))
                && Float.isFinite(packet.getXRot(0));
    }

    /** Returns whether the word has to wait, at least for the end of this moment between ticks. */
    private boolean waits(ServerboundMovePlayerPacket packet) {
        if (lastWord != done) {
            wordBefore = lastWord;
            lastWord = done;
        }
        if (run == null && waiting.isEmpty() || waiting.size() >= MOST_WAITING) {
            return false;
        }
        if (began == done) {
            first++;
        }
        // A position sent during lift can leave the queue after touchdown. It was
        // an observation of our step, never permission to move back up to that point.
        boolean lifted = run != null && run.airStep() && carries(done + 1);
        waiting.add(
                new Waiting(
                        done + lead,
                        () -> {
                            if (player.connection != null) {
                                player.connection.handleMovePlayer(
                                        lifted && !carries(done + 1) ? rotation(packet) : packet);
                            }
                        }));
        return true;
    }

    /**
     * A press waits with the words about the place, as it was made between them.
     *
     * @return false if it doesn't have to
     */
    static boolean waits(ServerPlayer player, Runnable press) {
        Walk walk = WALKS.get(player.getUUID());
        if (walk == null
                || walk.player != player
                || walk.run == null
                || walk.lead == 0
                || walk.waiting.size() >= MOST_WAITING) {
            return false;
        }
        walk.waiting.add(new Waiting(done + walk.lead, press));
        return true;
    }

    /** Before a tick: what came since the last one and doesn't have to wait any longer. */
    static void before() {
        for (Walk walk : List.copyOf(WALKS.values())) {
            if (walk.began == done && walk.first > 1 && walk.lead == 0) {
                // More than one tick of theirs came with the press: the line had stood still.
                long still = walk.lastWord - walk.wordBefore;
                // After a longer silence they stood still, and that says nothing of the line.
                long ticks = still > MOST_LEAD ? walk.first : Math.max(walk.first, still);
                walk.lead = (int) Math.min(MOST_LEAD, ticks - 1);
                walk.delay();
            }
            walk.release(done);
        }
    }

    private void delay() {
        List<Waiting> all = List.copyOf(waiting);
        waiting.clear();
        all.forEach(one -> waiting.add(new Waiting(one.due + lead, one.word)));
    }

    private void release(long until) {
        while (!waiting.isEmpty() && (run == null || waiting.peekFirst().due <= until)) {
            Waiting next = waiting.removeFirst();
            released = true;
            try {
                next.word.run();
            } finally {
                released = false;
            }
        }
    }

    private ServerboundMovePlayerPacket rotation(ServerboundMovePlayerPacket packet) {
        return new ServerboundMovePlayerPacket.Rot(
                packet.getYRot(player.getYRot()),
                packet.getXRot(player.getXRot()),
                player.onGround());
    }

    private ServerboundMovePlayerPacket hears(Vec3 at, ServerboundMovePlayerPacket packet) {
        if (carries(done + 1)) {
            claim = at;
            fresh = true;
            if (Rules.trial(run) && run.part().flight().isEmpty()) {
                // Like vanilla, infer takeoff from the ground edge. Never use the claimed height.
                if (!run.airStep() && !packet.isOnGround() && at.y > player.getY())
                    jumpAt = done + 1;
                return rotation(packet);
            }
            return still(packet);
        }
        if (stride == null) {
            return beside(at, packet);
        }
        claim = at;
        long since = done - carriedAt;
        if (since > PATIENCE + ping() || near(at, player.position())) {
            settle();
            return beside(at, packet);
        }
        if (since < SILENT && passed(at)) {
            return still(packet);
        }
        Vec3 allowed = stride.toward(at);
        if (near(allowed, at)) {
            settle();
            return beside(at, packet);
        }
        correct(done, false);
        return new ServerboundMovePlayerPacket.PosRot(
                allowed.x,
                allowed.y,
                allowed.z,
                packet.getYRot(player.getYRot()),
                packet.getXRot(player.getXRot()),
                packet.isOnGround());
    }

    /**
     * Their game shows others a little late, so in a move and right after it a place may be in the
     * middle of somebody. The body isn't put there. Whoever walks on comes out again.
     */
    private ServerboundMovePlayerPacket beside(Vec3 at, ServerboundMovePlayerPacket packet) {
        // Also as long as they are on their way back from such a place.
        boolean moves = run != null || done - ranAt <= PATIENCE + ping() || refused != null;
        if (moves && enters(at)) {
            refuse(at);
            return still(packet);
        }
        refused = null;
        return packet;
    }

    private boolean enters(Vec3 at) {
        AABB here = player.getBoundingBox();
        AABB there = here.move(at.subtract(player.position()));
        return Crowd.of(player).near(there, false).stream()
                .anyMatch(other -> there.intersects(other) && !here.intersects(other));
    }

    /** Whether the step went by here: the word is an older one that comes late. */
    private boolean passed(Vec3 at) {
        Vec3 from = null;
        for (Vec3 to : way) {
            if (from != null) {
                Vec3 part = to.subtract(from);
                double length = part.lengthSqr();
                double along = length == 0 ? 0 : at.subtract(from).dot(part) / length;
                if (near(from.add(part.scale(Math.clamp(along, 0.0, 1.0))), at)) {
                    return true;
                }
            }
            from = to;
        }
        return false;
    }

    /** The same without the place. */
    private static ServerboundMovePlayerPacket still(ServerboundMovePlayerPacket packet) {
        return packet.hasRotation()
                ? new ServerboundMovePlayerPacket.Rot(
                        packet.getYRot(0), packet.getXRot(0), packet.isOnGround())
                : new ServerboundMovePlayerPacket.StatusOnly(packet.isOnGround());
    }

    /**
     * Tells their game where the body is. Not again before it can have heard, except for the last
     * word at the end of a step.
     */
    private void correct(long tick, boolean always) {
        if (!always && tick - toldAt <= AGAIN + ping() || last == null) {
            return;
        }
        toldAt = tick;
        Stand stand = new Stand(player.position(), yaw, player.getXRot());
        Sync.send(player, RunMessage.of(player.getId(), Inbox.answered(player), last, stand, tick));
    }

    private int ping() {
        return player.connection == null
                ? 0
                : Math.clamp((player.connection.latency() + 49) / 50, 0, MOST_PING);
    }

    /** At the very end of a tick, after the engine. */
    static void tick(long tick) {
        done = tick;
        for (Walk walk : List.copyOf(WALKS.values())) {
            if (walk.tumble != null) {
                if (walk.awaits() || walk.carriedAt == tick) continue;
                if (!walk.tumble.advance(walk.player)) walk.tumble = null;
                walk.moved();
                continue;
            }
            // Those that waited come now, as if they had just arrived.
            if (walk.lead > 0) {
                walk.release(done);
            }
            walk.agree();
            walk.insist();
        }
    }

    private void agree() {
        long since = done - carriedAt;
        if (stride == null || since < SILENT || carries(done + 1)) {
            return;
        }
        // Who stands still sends nothing, so what they said long ago still holds.
        Vec3 word = claim != null || since <= PATIENCE + ping() ? claim : heard;
        if (word != null && Steps.may(player) && !awaits()) {
            Vec3 allowed = stride.toward(word);
            player.move(MoverType.SELF, allowed.subtract(player.position()));
            moved();
            // Not as long as they are still on their way back out of somebody.
            if (near(allowed, word)) {
                settle();
            } else if (since > PATIENCE + ping()) {
                settle();
                refuse(word);
            } else {
                // Who stands still says nothing more that could be answered.
                correct(done, false);
            }
        } else if (claim != null || since > PATIENCE + ping()) {
            settle();
        }
    }

    private void refuse(Vec3 at) {
        refused = at;
        refusedAt = done;
    }

    /**
     * Whoever walks on after a refused word is right again with the next one. Who stands still
     * would stay elsewhere in their own game than here, so they are told.
     */
    private void insist() {
        if (refused == null) {
            return;
        }
        boolean agreed = near(refused, player.position()) && !enters(refused);
        boolean late = run == null && done - ranAt > INSISTS;
        // A new step has both sides compare again by itself.
        if (agreed || late || carries(done + 1)) {
            refused = null;
        } else if (done - refusedAt >= SILENT && Steps.may(player) && !awaits()) {
            correct(done, false);
        }
    }

    /** Both sides agree where the body is, or have to by now. */
    private void settle() {
        stride = null;
        claim = null;
    }

    static void forget(ServerPlayer player) {
        WALKS.remove(player.getUUID());
    }

    static void clear() {
        WALKS.clear();
        done = 0;
    }
}
