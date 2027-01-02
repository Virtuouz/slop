package io.github.virtuouz.slop.combat.impl.clip;

import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.move.Track;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Inertia;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.util.ArrayList;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** Carry the last rendered motion through changes of authored body, weapon and support. */
public final class DrawnMotion {
    public record Layers(boolean joins, boolean terrain, boolean look, boolean stops) {
        public static final Layers RAW = new Layers(false, false, false, false);
        public static final Layers GAME = new Layers(true, true, true, true);
    }

    private final Layers layers;
    private PoleJoin poles;

    /** Legacy two-hand files use rotation tracks. Join their solved stations like a JointTake. */
    public void poleTracks(boolean enabled) {
        if (!enabled) poles = null;
        else if (poles == null) poles = new PoleJoin();
    }

    private float pitch;
    private double lastPicture = Double.NaN;
    private java.util.function.ToDoubleFunction<Vec3> floor;
    private float aim;

    public void environment(float down, java.util.function.ToDoubleFunction<Vec3> height) {
        aim = down;
        floor = height;
    }

    private static Limb lift(Limb leg, float height) {
        if (height == 0 || leg.bend().sections() == null) return leg;
        var b = leg.bend();
        var shape = b.sections();
        var offset = leg.turn().transformInverse(new Vector3f(0, -height * 16 / .9375f, 0));
        return new Limb(
                leg.at(),
                leg.turn(),
                new Bend(
                        0,
                        b.joint(),
                        0,
                        null,
                        b.aside(),
                        null,
                        new io.github.virtuouz.slop.combat.impl.pose.Sections(
                                shape.joint(),
                                shape.end(),
                                new Vector3f(shape.middle()).fma(.5f, offset),
                                new Vector3f(shape.tip()).add(offset),
                                shape.lower(),
                                shape.last())));
    }

    private float rightRise, leftRise;

    private float rise(Limb leg, Matrix4f model, Vec3 origin) {
        if (!layers.terrain || floor == null) return 0;
        var sole = origin.add(new Vec3(model.transformPosition(leg.point(new Vector3f(0, 12, 0)))));
        double delta = floor.applyAsDouble(sole);
        return (float) Math.clamp(delta, -.4, .4);
    }

    private Stance.Solved authored(
            Clip clip, double tick, boolean mirror, double time, Matrix4f model, Vec3 origin) {
        var pose = clip.take().pose(tick, mirror);
        float u =
                Double.isNaN(lastPicture)
                        ? 1
                        : (float) (1 - Math.exp(-Math.max(0, time - lastPicture)));
        lastPicture = time;
        pitch += u * ((layers.look ? Math.clamp(aim, -.18f, .18f) : 0) - pitch);
        rightRise += u * (rise(pose.mainLeg(), model, origin) - rightRise);
        leftRise += u * (rise(pose.otherLeg(), model, origin) - leftRise);
        return new Stance.Solved(
                pose.neck(),
                pose.chest(),
                pose.waist(),
                new Quaternionf(pose.head()).rotateX(pitch),
                pose.main(),
                pose.other(),
                lift(pose.mainLeg(), rightRise),
                lift(pose.otherLeg(), leftRise),
                pose.hips(),
                pose.followed());
    }

    public DrawnMotion() {
        this(Layers.GAME);
    }

    public DrawnMotion(Layers layers) {
        this.layers = layers;
    }

    private final Inertia<Stance.Solved> join = new Inertia<>(Stance.Solved::shifted);
    private Clip previous;
    private final Inertia<Stance> item = new Inertia<>(Stance::mended);
    private boolean returning;
    private boolean runningEntry;
    private float lastWeight;
    private double clock;
    private boolean started;

    /**
     * Export subtracts the full authored root from the hips. Player travel only replaces the
     * tick-scale component. Restore the sub-tick displacement before planting, using the five
     * quarter-tick samples spanning one tick. Preserve the clip endpoints.
     */
    static Vec3 detail(Track root, double tick) {
        double span = Math.min(.5, Math.min(tick, root.ticks() - tick));
        if (span <= 0) return Vec3.ZERO;
        var delta = root.at(tick).place().mul(4);
        for (int i = 1; i <= 2; i++) {
            delta.sub(root.at(tick - span * i / 2).place());
            delta.sub(root.at(tick + span * i / 2).place());
        }
        return new Vec3(delta.x, delta.y, delta.z).scale(.2);
    }

    private JointTake flight;
    private boolean linear;

    // Some exporters split travel into straight one-tick strides. The dense hip
    // has these exact corners subtracted, but client travel has continuous speed.
    // Detect that representation once per take, allowing for millimetre packing.
    static boolean straight(Vector3f a, Vector3f mid, Vector3f b) {
        return Math.abs(a.x + b.x - 2 * mid.x) <= .0021f
                && Math.abs(a.z + b.z - 2 * mid.z) <= .0021f;
    }

    private static boolean strides(Clip clip) {
        var take = clip.take();
        int root = take.count;
        for (int t = 0; t + 1 <= clip.ticks(); t++) {
            if (!straight(
                    take.position(root, t, false),
                    take.position(root, t + .5, false),
                    take.position(root, t + 1, false))) return false;
        }
        return true;
    }

    /**
     * Return only the corner removed with the authored root. Use a full tick either side of a
     * vertical landing and half a tick for horizontal strides.
     */
    public Vec3 flightDetail(Clip clip, double tick, boolean mirror) {
        if (flight != clip.take()) {
            flight = clip.take();
            linear = strides(clip);
        }
        if (!linear) return Vec3.ZERO;
        double span = Math.min(1, Math.min(tick, clip.ticks() - tick));
        if (span <= 0) return Vec3.ZERO;
        int root = flight.count;
        var d = flight.position(root, tick, mirror).mul(4);
        for (int i = -2; i <= 2; i++) {
            if (i == 0) continue;
            var v = flight.position(root, tick + i * Math.min(.5, span) / 2, mirror);
            if (span > .5) v.y = flight.position(root, tick + i * span / 2, mirror).y;
            d.sub(v);
        }
        return new Vec3(d).scale(.2);
    }

    private Support travelSupport;
    private Track travel;

    public Vec3 travel(Support support, double tick, boolean mirror) {
        if (support != travelSupport) {
            travel = counterMotion(support.art().root(), support.pelvis());
            travelSupport = support;
        }
        var v = travel.at(tick).place();
        return new Vec3(mirror ? -v.x : v.x, v.y, v.z);
    }

    // Only restore what the export took out of the hips. An independent
    // change in travel (for example a push against a wall) stays on the server.
    static Track counterMotion(Track root, Track hips) {
        var keys = new ArrayList<Track.Key>();
        for (float t = 0; t < root.ticks(); t += .25f) {
            var d = detail(root, t);
            double size = d.lengthSqr();
            double part = size < 1e-12 ? 0 : Math.clamp(-detail(hips, t).dot(d) / size, 0, 1);
            var v = d.scale(part);
            keys.add(new Track.Key(t, (float) v.x, (float) v.y, (float) v.z, 0, 0, 0, 1));
        }
        keys.add(new Track.Key(root.ticks(), 0, 0, 0, 0, 0, 0, 1));
        return new Track(keys);
    }

    public boolean needsGuard(double time) {
        return !started || time - clock > 1.5;
    }

    public void guard(Stance.Solved pose, Stance held, double time) {
        clock = time;
        if (unposed != null) pose = unposed;
        if (previous != null) {
            previous = null;
            transition++;
        }
        join.at(transition, time, time, pose, Stance.Solved::shifted);
        item.at(transition, time, time, held, Stance::mended);
        // JOML defaults w to one. Here w is a signed slide in model pixels.
        socket.at(transition, time, time, new Vector4f(0f), DrawnMotion::shift);
        otherSocket.at(transition, time, time, new Vector4f(0f), DrawnMotion::shift);
        lastWeight = 0;
        returning = false;
        started = true;
    }

    /**
     * Integrate the linear change from the previous step to this one. A cubic pinned to both server
     * samples can overshoot a sharp turn. This quadratic B-spline stays in their convex hull and
     * lags by half a tick at constant speed. Only used in XZ.
     */
    public static Vec3 travelArc(Vec3 start, Vec3 velocity, Vec3 step, double u) {
        return start.add(step.scale(.5 * u * u)).subtract(velocity.scale(.5 * (1 - u) * (1 - u)));
    }

    /**
     * Keep acceleration continuous through a leap, including the turn before landing. Four measured
     * positions give a cubic B-spline one picture tick behind the player.
     */
    public static Vec3 flightArc(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double u) {
        double v = 1 - u;
        return b.add(a.subtract(b).scale(v * v * v / 6))
                .add(c.subtract(b).scale((4 - 6 * v * v + 3 * v * v * v) / 6))
                .add(d.subtract(b).scale(u * u * u / 6));
    }

    static double lead(double remaining) {
        return remaining * remaining / (remaining + 1);
    }

    private boolean compressed;
    private double arcStart;
    private double carriedAt = Double.NEGATIVE_INFINITY;
    private float clearance;
    private boolean recovery;

    // A linked plant needs the final approach right up to the support change.
    // The normal return still starts when the run actually ends.
    static boolean canRecoverEarly(String graph, boolean linked) {
        return !linked || !CONTACTS.containsKey(graph);
    }

    public boolean recovering() {
        return recovery;
    }

    /**
     * During an accelerated entry, aim at the landing drawing. Let its clock take over with unit
     * slope before the join ends. Share that clock with both sockets.
     */
    public double pickup(Playing.Now now, double time) {
        runningEntry = false;
        recovery = false;
        if (now.kind() != Playing.Kind.RUNS) {
            compressed = false;
            return now.tick();
        }
        var run = now.run();
        double sample = now.sample(time);
        runningEntry = run.plan().id().getPath().startsWith("dagger/") && run.part().from() == 0;
        // Begin the return while a terminal recovery still has velocity.
        recovery =
                now.weight() == 1
                        && run.part().rest().isEmpty()
                        && !run.part().blows().isEmpty()
                        && run.end() - sample <= 2
                        && canRecoverEarly(
                                run.plan().id().toString(), !run.part().links().isEmpty())
                        && run.part().blows().stream()
                                .allMatch(b -> b.at().end() < now.tick() - run.part().from());
        double remaining = until - time;
        if (previous == null || visit != now.change() || returning) {
            remaining = previous == null ? 5 : 4;
            compressed = run.tick(sample + remaining) - run.tick(sample) > 2 * remaining;
        }
        // A linked passage continues in this same take. Its next frame is not guard.
        if (run.plan().id().getPath().startsWith("dagger/") && !run.part().links().isEmpty())
            recovery = false;
        // From standing, pick up the loaded stride instead of first chasing
        // the receding arm of a run already in progress. Meet its clock at five.
        if (runningEntry
                && now.tick() < 5
                && (run.node().equals("main") || run.node().equals("one_main"))) {
            double u = now.tick() / 5;
            return 3 + u * u * (1 + u);
        }
        if (!compressed || remaining <= 0) return now.tick();
        double lead = lead(remaining);
        return run.part().from() + run.tick(Math.min(run.end(), sample + lead));
    }

    private int visit;
    private int transition;
    private double until;
    private double deadline = Double.POSITIVE_INFINITY;
    private static final java.util.Map<String, java.util.function.ToDoubleFunction<String>>
            CONTACTS = new java.util.concurrent.ConcurrentHashMap<>();

    /** First exact pose, in local ticks from node entry. Infinity keeps the normal join. */
    public static void contacts(String graph, java.util.function.ToDoubleFunction<String> ticks) {
        CONTACTS.put(graph, ticks);
    }

    public static double contact(String graph, String node) {
        var lookup = CONTACTS.get(graph);
        return lookup == null ? Double.POSITIVE_INFINITY : lookup.applyAsDouble(node);
    }

    private Stance.Solved unposed;

    public void contact(
            io.github.virtuouz.slop.combat.impl.move.Run run,
            double clock,
            double tick,
            Stance.Solved unposed) {
        this.unposed = unposed;
        double target = contact(run.plan().id().toString(), run.node());
        deadline =
                Double.isFinite(target)
                        ? clock + run.time(target) - run.time(tick - run.part().from())
                        : Double.POSITIVE_INFINITY;
    }

    /** Existing joins stay on their old clock unless this node owns an early contact. */
    public static double remaining(double first, double phase, double fallback) {
        return Double.isFinite(first) ? Math.min(fallback, Math.max(0, first - phase)) : fallback;
    }

    private static final java.util.Map<String, java.util.function.ToDoubleFunction<String>> BRACES =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** Keep the drawn root relative to its entry while the item bears weight. */
    public static void braces(String graph, java.util.function.ToDoubleFunction<String> release) {
        BRACES.put(graph, release);
    }

    public static double brace(String graph, String node, double phase) {
        var lookup = BRACES.get(graph);
        if (lookup == null) return 0;
        double release = lookup.applyAsDouble(node);
        if (!(release > 0)) return 0;
        double u = Math.clamp((phase - release) / 4, 0, 1);
        return 1 - u * u * (3 - 2 * u);
    }

    /**
     * The usual item transform also changes as the arm is posed. Freeze both endpoints once so
     * crossing a half-turn cannot reverse an ongoing roll.
     */
    public static final class Pickup {
        private Quaternionf origin;
        private Quaternionf target;

        public Quaternionf at(Quaternionf from, Quaternionf to, Vector3f axis, float weight) {
            if (origin == null) {
                origin = new Quaternionf(from);
                target = new Quaternionf(to);
            }
            return pickupTurn(origin, target, axis, weight);
        }
    }

    /**
     * Swing the long axis on the short arc, then roll around it. A blade half-turn must not reverse
     * the direction of the shaft between pictures.
     */
    public static Quaternionf pickupTurn(
            Quaternionf from, Quaternionf to, Vector3f axis, float weight) {
        Vector3f a = from.transform(new Vector3f(axis));
        Vector3f b = to.transform(new Vector3f(axis));
        Quaternionf swing = new Quaternionf().rotationTo(a, b);
        Quaternionf roll = new Quaternionf(swing).mul(from).invert().mul(to);
        return new Quaternionf()
                .slerp(swing, weight)
                .mul(from)
                .mul(new Quaternionf().slerp(roll, weight));
    }

    public static double engage(double deadline, double phase) {
        return deadline == 1 ? Math.clamp(phase, 0, 1) : 1;
    }

    /** A blocked step must give up its root offset continuously. */
    public static double correction(double distance) {
        double u = Math.clamp((distance - .9) / .8, 0, 1);
        return 1 - u * u * (3 - 2 * u);
    }

    private Inertia<Stance.Solved> legs;

    /**
     * Only the upper body owes an instantaneous replant. Keep the counterweight leg's incoming
     * velocity through the first drive.
     */
    public Stance.Solved braceLegs(String graph, Stance.Solved pose, boolean immediate) {
        if (!BRACES.containsKey(graph)) return pose;
        if (legs == null) legs = new Inertia<>(Stance.Solved::shifted);
        var lower =
                legs.at(
                        transition,
                        clock,
                        immediate ? clock + 4 : clock,
                        pose,
                        Stance.Solved::shifted);
        if (!immediate || lower == pose) return pose;
        return new Stance.Solved(
                pose.neck(),
                pose.chest(),
                pose.waist(),
                pose.head(),
                pose.main(),
                pose.other(),
                carried(pose.mainLeg(), lower.mainLeg()),
                carried(pose.otherLeg(), lower.otherLeg()),
                pose.hips(),
                pose.followed());
    }

    // Preserve the loaded pelvis. Only the leg rotations continue after support.
    static Limb carried(Limb planted, Limb moving) {
        return new Limb(planted.at(), moving.turn(), moving.bend());
    }

    public static float slide(JointTake take, double tick, boolean mirror, float mount) {
        return take.socket(tick, mirror).w / 16 - mount / .9375F;
    }

    static double limit(double normal, double deadline, boolean exiting) {
        return exiting ? normal : Math.min(normal, deadline);
    }

    private final Step right = new Step();
    private final Step left = new Step();

    public int edge(boolean main) {
        return (main ? right : left).edge;
    }

    public Stance.Solved sample(
            Clip clip,
            Support support,
            double tick,
            boolean mirror,
            Stance.Solved guard,
            float weight,
            int change,
            double time,
            double end,
            Matrix4f model,
            Vec3 origin) {
        clock = time;
        if (clip.take() != null && !layers.joins())
            return authored(clip, tick, mirror, time, model, origin);
        if (unposed != null) guard = unposed;
        boolean continuing = previous == clip && visit == change;
        boolean out =
                continuing
                        && (recovery || weight < lastWeight || returning && weight == lastWeight);
        if (!continuing || out != returning) {
            transition++;
            arcStart = time;
            clearance = 0;
            if (compressed && !out && clip.take() != null) {
                // A rapid overhead pickup carries the trailing handle across the face.
                // Plan one low arc from the incoming wrist height. Both hands follow
                // that arc, with zero extra velocity at entry and at takeover.
                float hand = clip.take().position(6, tick, mirror).y;
                float neck = clip.take().position(2, tick, mirror).y;
                clearance = Math.clamp(hand - neck + .18f, 0, .36f);
            }
            until =
                    limit(
                            time
                                    + (out
                                            ? (recovery ? 5 : 3)
                                            : runningEntry ? 6.5 : previous == null ? 5 : 4),
                            deadline,
                            out);
            previous = clip;
            visit = change;
            returning = out;
        }
        lastWeight = weight;
        if (!started && guard != null) {
            join.at(0, time - .25, time - .25, guard, Stance.Solved::shifted);
        }
        started = true;
        if (out && guard != null)
            return join.at(transition, time, until, guard, Stance.Solved::shifted);
        if (clip.take() != null) {
            var pose =
                    join.at(
                            transition,
                            time,
                            until,
                            authored(clip, tick, mirror, time, model, origin),
                            Stance.Solved::shifted);
            if (clearance == 0 || time >= arcStart + 5 || time == carriedAt) return pose;
            carriedAt = time;
            float u = (float) ((time - arcStart) / 5);
            float drop = -clearance * 16 * u * u * (1 - u) * (1 - u);
            var carried =
                    new Stance.Solved(
                            pose.neck(),
                            pose.chest(),
                            pose.waist(),
                            pose.head(),
                            lift(pose.main(), drop),
                            lift(pose.other(), drop),
                            pose.mainLeg(),
                            pose.otherLeg(),
                            pose.hips(),
                            pose.followed());
            join.shown(time, carried);
            return carried;
        }
        var body = Drawing.joints(clip, tick, mirror);
        if (poles != null) body = poles.bend(body, time);
        var back = new Matrix4f(model).invert();
        var a = right.place("right", support, tick, body.mainLeg(), model, back, origin, weight);
        var b = left.place("left", support, tick, body.otherLeg(), model, back, origin, weight);
        var planted =
                new Stance.Solved(
                        body.neck(),
                        body.chest(),
                        body.waist(),
                        body.head(),
                        body.main(),
                        body.other(),
                        a,
                        b,
                        body.hips(),
                        body.followed());
        if (poles != null) planted = PoleJoin.stations(planted, mirror);
        return join.at(transition, time, until, planted, Stance.Solved::shifted);
    }

    /** The item must follow the same pickup arc as the hand. */
    public Stance held(Stance drawing, Stance guard) {
        if (!layers.joins()) return drawing;
        return item.at(transition, clock, until, returning ? guard : drawing, Stance::mended);
    }

    private final Inertia<Vector4f> otherSocket = new Inertia<>(DrawnMotion::shift);
    private final Inertia<Vector4f> socket = new Inertia<>(DrawnMotion::shift);

    private static Vector4f shift(Vector4f at, Vector4f from, Vector4f to, float weight) {
        return new Vector4f(from).sub(to).mul(weight).add(at);
    }

    /**
     * Join the two socket offsets, then place the item on the drawn palm. Joining two world points
     * separately lets the shaft cut across the hand.
     */
    public Vector3f pivot(JointTake take, double tick, boolean mirror, Limb arm, Stance held) {
        return pivot(take, tick, mirror, arm, held, 0);
    }

    /** Signed distance in blocks from the model grip to the exported weapon joint. */
    public Vector3f pivot(
            JointTake take, double tick, boolean mirror, Limb arm, Stance held, float mount) {
        return pivot(take, tick, mirror, arm, held, mount, false);
    }

    public Vector3f pivot(
            JointTake take,
            double tick,
            boolean mirror,
            Limb arm,
            Stance held,
            float mount,
            boolean other) {
        var target = returning ? new Vector4f(0f) : take.socket(tick, mirror, other);
        if (!returning) target.w -= mount * 16 / .9375F;
        var local =
                layers.joins()
                        ? (other ? otherSocket : socket)
                                .at(transition, clock, until, target, DrawnMotion::shift)
                        : target;
        var palm = arm.end().transform(new Vector3f(local.x, local.y, local.z));
        return palm.fma(local.w, (other ? held.other() : held.main()).blade());
    }

    private static final class Step {
        private int edge;
        private Support.Span span;
        private Vec3 anchor;
        private final Vector3f residual = new Vector3f();

        Limb place(
                String name,
                Support support,
                double tick,
                Limb leg,
                Matrix4f model,
                Matrix4f back,
                Vec3 origin,
                float weight) {
            Support.Span next = null;
            for (var s : support.art().spans()) {
                if (s.point().startsWith(name)
                        && tick >= s.from()
                        && (tick < s.to()
                                || tick == s.to() && tick == support.art().root().ticks())) {
                    next = s;
                    break;
                }
            }
            if (next == null || next.mode() == Support.Mode.SLIDE) {
                span = null;
                edge = 0;
                residual.zero();
                return leg;
            }
            if (next.mode() == Support.Mode.RELEASE) {
                span = next;
                edge = 0;
                float u = (float) ((tick - next.from()) / (next.to() - next.from()));
                return aim(
                        leg, new Vector3f(residual).mul(weight * (1 - u) * (1 - u) * (1 + 2 * u)));
            }
            edge = next.point().endsWith("_toe") ? -2 : 2;
            var point = leg.point(new Vector3f(0, 12, edge));
            if (span != next) {
                span = next;
                anchor = origin.add(new Vec3(model.transformPosition(new Vector3f(point))));
            }
            back.transformPosition(anchor.subtract(origin).toVector3f(), residual).sub(point);
            return aim(leg, new Vector3f(residual).mul(weight));
        }

        // Rotate the authored bend plane by the shortest arc. Preserve its twist even
        // at full extension, where a pole inferred from the knee becomes indeterminate.
        private Limb aim(Limb leg, Vector3f delta) {
            if (delta.lengthSquared() < 1e-8f) return leg;
            int z = span.point().endsWith("_toe") ? -2 : 2;
            Vector3f to = leg.point(new Vector3f(0, 12, z)).sub(leg.at()).add(delta);
            float angle = leg.bend().angle();
            // Damped length solve near a straight knee. The small remaining reach
            // error goes into the hip socket, never into the trunk or the hands.
            for (int i = 0; i < 4; i++) {
                float length = chord(angle, z).length();
                float slope = (chord(angle + .01f, z).length() - length) * 100;
                angle =
                        Math.clamp(
                                angle + (to.length() - length) * slope / (slope * slope + 12f),
                                Math.min(leg.bend().angle(), .41f),
                                2.6f);
            }
            var from = leg.turn().transform(chord(angle, z));
            if (to.lengthSquared() < 1e-6f) return leg;
            var turn = new Quaternionf().rotationTo(from, to).mul(leg.turn());
            var miss = new Vector3f(to).sub(turn.transform(chord(angle, z)));
            if (miss.lengthSquared() > 4) miss.normalize(2);
            return new Limb(miss.add(leg.at()), turn, new Bend(angle, 6, 0));
        }

        private Vector3f chord(float angle, int z) {
            return new Bend(angle, 6, 0).move(new Vector3f(0, 12, z));
        }
    }
}
