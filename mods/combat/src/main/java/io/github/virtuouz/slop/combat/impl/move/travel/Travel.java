package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import java.util.HashSet;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

/**
 * Carries a body along its step and turns its blows toward its look. A creature goes as its step
 * says, through whoever stands there. A player's step also stops at ledges and before others, see
 * {@link Stride} and {@link Walk}.
 */
public final class Travel {
    /** So many blocks further in a tick than its speed explains, and a body was put there. */
    private static final double LEAP = 2;

    private Travel() {}

    /** Predict touchdown over the landing column. Collision still decides every actual step. */
    public static Run forecast(Run run, LivingEntity body) {
        run = forecastThrow(run, body);
        var air = run.airPhase();
        if (air == null) return run;
        double estimate = run.timing().real(air.landing());
        if (run.ballistic() == null) {
            // Pace a late press from the current column. A ledge can only delay the contact.
            double depth =
                    -Entity.collideBoundingBox(
                                    body,
                                    new Vec3(0, -8, 0),
                                    body.getBoundingBox(),
                                    body.level(),
                                    List.of())
                            .y;
            double v =
                    body instanceof ServerPlayer
                            ? body.getKnownMovement().y
                            : body.getDeltaMovement().y;
            estimate = Math.clamp((v + Math.sqrt(v * v + .16 * depth)) / .08 + .5, 1, 14);
        }
        return air.waitForGround(run, estimate);
    }

    public static boolean supported(LivingEntity body) {
        if (body.isInWater()
                || !body.level().noBlockCollision(body, body.getBoundingBox().move(0, -1e-4, 0)))
            return true;
        // Vanilla can refresh the swimming flag before this tick's movement.
        var feet = body.blockPosition();
        var fluid = body.level().getFluidState(feet);
        return fluid.is(FluidTags.WATER)
                && body.getY() < feet.getY() + fluid.getHeight(body.level(), feet);
    }

    private static Run forecastThrow(Run run, LivingEntity body) {
        var arc = run.ballistic();
        if (arc == null) return run;
        double top = arc.position(arc.peak()).y;
        double high = Math.min(top, body.level().getMaxBuildHeight() + 1 - body.getY());
        double depth = body.getY() + high - body.level().getMinBuildHeight() + 1;
        if (depth <= 0 || high <= 0) return run;
        // A lower floor moves the landing column forward. Stop if terrain alternates.
        var seen = new HashSet<Double>();
        while (true) {
            Vec3 end = level(run.stepped(run.time(arc.landing())), body.getYRot());
            var box = body.getBoundingBox().move(end.x, high, end.z);
            double down =
                    Entity.collideBoundingBox(
                                    body, new Vec3(0, -depth, 0), box, body.level(), List.of())
                            .y;
            double floor = high + down;
            if (down <= -depth || !seen.add(floor) || Math.abs(floor - end.y) < 1e-6) return run;
            double duration = arc.descent(floor);
            if (!(duration > arc.peak())) return run;
            run = run.flying(duration);
        }
    }

    public static Stand stand(LivingEntity body) {
        return new Stand(body.position(), body.getYRot(), body.getXRot());
    }

    /**
     * Where a body in a move is and which way its steps go: along the facing of the move, not where
     * the body looks by now.
     *
     * @param last as the last tick left it
     */
    public static Stand standing(LivingEntity body, Stand last) {
        return new Stand(body.position(), last.yaw(), last.pitch());
    }

    /**
     * Moves the body for one tick and says what came of it. If it was put somewhere else since the
     * last one, the tick begins there: a blade never passes over what lies in between.
     */
    public static Footing move(LivingEntity body, Run run, Stand last, long tick) {
        Stand before = leapt(body, last) ? standing(body, last) : last;
        if (body instanceof ServerPlayer player) {
            Walk.of(player).go(run, before, tick);
        } else {
            Vec3 wanted = wanted(run, before, tick);
            if (wanted.lengthSqr() > 0) {
                body.move(MoverType.SELF, wanted);
            }
        }
        Stand look =
                turned(
                        run,
                        before,
                        new Stand(body.position(), body.getYRot(), body.getXRot()),
                        tick,
                        faces(run, tick) ? mark(run, body, Crowd.of(body)) : null);
        Footing footing = new Footing(tick, before, look, body.onGround());
        Sync.stood(body, run, footing);
        return footing;
    }

    /** Only a pinned trial revision uses fractional travel. */
    public static boolean split(LivingEntity body) {
        return Sync.life(body).trial();
    }

    /** Commit just this interval. Its accepted endpoint becomes the next origin. */
    public static Footing move(
            LivingEntity body, Run run, Stand before, long tick, double from, double to) {
        Vec3 requested;
        if (body instanceof ServerPlayer player) {
            requested = Walk.of(player).go(run, before, tick, from, to, true);
        } else {
            requested = gone(run, from, to, before.yaw());
            if (requested.lengthSqr() > 0) body.move(MoverType.SELF, requested);
        }
        double at = run.tick((from + to) / 2);
        Stand look = stand(body);
        Graph.Turn face = run.part().face().orElse(null);
        Stand accepted;
        if (StrikeFacing.active(run)) {
            accepted =
                    StrikeFacing.face(run, before, look, from, to, mark(run, body, Crowd.of(body)));
        } else if (run.passes() && face != null && at >= face.first() && at < face.end()) {
            Stand full = turned(run, before, look, tick, mark(run, body, Crowd.of(body)));
            accepted = before.toward(full, to - from).at(look.feet());
        } else {
            double limit =
                    run.part().turn().stream()
                                    .filter(turn -> at >= turn.first() && at < turn.end())
                                    .mapToDouble(Graph.Turn::degrees)
                                    .max()
                                    .orElse(0)
                            * (to - from);
            if (run.inFlight(from, to)
                    || run.part().flight().filter(f -> at >= f.launch()).isPresent()) limit = 0;
            double yaw = Mth.wrapDegrees(look.yaw() - before.yaw());
            accepted =
                    new Stand(
                            look.feet(),
                            before.yaw() + Math.clamp(yaw, -limit, limit),
                            before.pitch()
                                    + Math.clamp(look.pitch() - before.pitch(), -limit, limit));
        }
        return new Footing(tick, before, accepted, body.onGround(), from, to, requested);
    }

    public static void moved(LivingEntity body, Run run, Footing footing) {
        Sync.stood(body, run, footing);
    }

    /** Whether a body got further since the last tick than it can have moved. */
    public static boolean leapt(LivingEntity body, Stand last) {
        double speed = body.getRootVehicle().getKnownMovement().length();
        return body.position().distanceTo(last.feet()) > speed + LEAP;
    }

    /** Which way the step goes in this tick, in the world and before anything stops it. */
    public static Vec3 wanted(Run run, Stand before, long tick) {
        return gone(run, since(run, tick), tick, before.yaw());
    }

    /**
     * How far a run's step takes the body between two moments, in the world. A way past somebody
     * was laid out there as it began, and no longer follows the facing.
     *
     * @param yaw which way the move faces
     */
    static Vec3 gone(Run run, double from, double to, double yaw) {
        if (run.passes()) {
            return run.passedBy(to).subtract(run.passedBy(from));
        }
        return level(run.stepped(to).subtract(run.stepped(from)), yaw);
    }

    static double speed(Run run, boolean sprinting, Vec3 last) {
        if (!run.inheritsSpeed() || !sprinting && !run.ask().from().contains(Graph.From.SPRINT))
            return 0;
        return last.horizontalDistance();
    }

    /** Borrow from the rest of the forward step, keeping its end and the authored lift. */
    static Vec3 gone(Run run, double from, double to, double yaw, double speed) {
        Vec3 drawn = gone(run, from, to, yaw);
        if (speed == 0 || !run.inheritsSpeed()) return drawn;
        double first = Math.min(run.start() + 1, run.time(run.step().getLast().tick()));
        if (first <= run.start()) return drawn;
        double after = run.stepped(first).z;
        double far = run.step().getLast().at().z;
        if (after >= speed || after >= far) return drawn;
        double extra = Math.min(speed, far) - after;
        double delta = advance(run, to, first, far, after) - advance(run, from, first, far, after);
        return drawn.add(level(new Vec3(0, 0, extra * delta), yaw));
    }

    private static double advance(Run run, double time, double first, double far, double after) {
        if (time <= first) return Math.clamp((time - run.start()) / (first - run.start()), 0, 1);
        return Math.clamp((far - run.stepped(time).z) / (far - after), 0, 1);
    }

    /**
     * From when on a tick moves the body. A node that began in the middle of the last tick has
     * moved nothing yet: that tick went by the node before. This one makes up for it, or a phrase
     * would lose a bit of each step.
     */
    static double since(Run run, long tick) {
        return run.start() > tick - 2 ? run.start() : tick - 1;
    }

    /** A step in the world. It doesn't follow the look up and down. */
    static Vec3 level(Vec3 step, double yaw) {
        return new Stand(Vec3.ZERO, yaw, 0).world(new Vector3d(step.x, step.y, step.z), 0, 0);
    }

    /** As far from the body as somebody it passed is looked for, to turn to them. */
    private static final double SIGHT = 12;

    // A turn to somebody takes so many ticks to get up to its speed, and slows down by this share
    // of what is left of it, but never below so many degrees a tick.
    private static final double GATHERS = 3;
    private static final double SLOWS = 0.35;
    private static final double LEAST = 2;

    /** Whether a tick of the run turns it to whom it passed, and not toward the look. */
    public static boolean faces(Run run, long tick) {
        double at = run.tick(tick - 1);
        if (StrikeFacing.active(run)) return true;
        return run.passes()
                && run.part().face().filter(f -> at >= f.first() && at < f.end()).isPresent();
    }

    /** Where the one it passed is now, or null if they are gone. */
    @Nullable
    public static Vec3 mark(Run run, LivingEntity body, Crowd crowd) {
        if (StrikeFacing.active(run)) {
            var enemy = StrikeFacing.target(run, body, crowd);
            return enemy == null ? null : enemy.box().getCenter();
        }
        int id = run.passed().body();
        for (Crowd.Body other : crowd.bodies(body.getBoundingBox().inflate(SIGHT))) {
            if (other.id() == id) {
                return other.box().getCenter();
            }
        }
        return null;
    }

    /** Toward where the body looks, as far as the move lets it turn in this tick. */
    public static Stand turned(Run run, Stand before, Stand wanted, long tick) {
        return turned(run, before, wanted, tick, null);
    }

    /**
     * The same, but while the node faces whom it passed, the move turns to them by itself, the
     * shortest way, and the look adds nothing. So no player's game can gain a wider turn than the
     * file gives, or a longer one.
     *
     * @param mark where they are, or null
     */
    public static Stand turned(
            Run run, Stand before, Stand wanted, long tick, @Nullable Vec3 mark) {
        if (StrikeFacing.active(run))
            return StrikeFacing.face(
                    run, before, wanted, Math.max(tick - 1, run.start()), tick, mark);
        if (faces(run, tick)) {
            Vec3 to = mark == null ? Vec3.ZERO : mark.subtract(wanted.feet()).multiply(1, 0, 1);
            if (to.lengthSqr() < 0.01) {
                return new Stand(wanted.feet(), before.yaw(), before.pitch());
            }
            Graph.Turn face = run.part().face().orElseThrow();
            double left = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-to.x, to.z)) - before.yaw());
            double since = run.tick(tick - 1) - face.first() + 1;
            double most = face.degrees() * Math.clamp(since / GATHERS, 0.0, 1.0);
            // A late change of bearing still needs to fit in the ticks left for the turn.
            double remaining = Math.max(1, Math.ceil(run.time(face.end())) - tick + 1);
            double share = Math.max(SLOWS, 1 / remaining);
            double by =
                    Math.min(
                            Math.min(most, Math.abs(left)),
                            Math.max(LEAST, Math.abs(left) * share));
            return new Stand(wanted.feet(), before.yaw() + Math.copySign(by, left), before.pitch());
        }
        double at = run.tick(tick - 1);
        // The tick of a take-off still begins before it, but the way was looked at already.
        boolean leaps = Stride.leaps(run, tick) || run.inFlight(tick - 1, tick);
        double most =
                run.part().turn().stream()
                        .filter(turn -> !leaps && at >= turn.first() && at < turn.end())
                        .mapToDouble(Graph.Turn::degrees)
                        .max()
                        .orElse(0);
        double yaw = Mth.wrapDegrees(wanted.yaw() - before.yaw());
        double pitch = wanted.pitch() - before.pitch();
        return new Stand(
                wanted.feet(),
                before.yaw() + Math.clamp(yaw, -most, most),
                before.pitch() + Math.clamp(pitch, -most, most));
    }
}
