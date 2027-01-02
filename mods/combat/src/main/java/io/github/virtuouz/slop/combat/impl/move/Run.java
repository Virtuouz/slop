package io.github.virtuouz.slop.combat.impl.move;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.core.api.combat.MoveDriver.Entry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

/**
 * A move that somebody is doing. It never changes: each new state is a new one. The server's is the
 * truth, a player's game keeps its own for the picture. Times are the server's ticks, with
 * fractions.
 *
 * @param action counts up with every press that was accepted. A landing goes on in the same action
 * @param node the part of the move that runs
 * @param way which of the graph's ways in led to this node, or -1. Its step may replace the node's
 * @param steered which of the node's steps the player chose, or none
 * @param start when the node began
 * @param before how long the action took before this node
 * @param behind how many ticks of the clip a landing came too soon. They are made up for within a
 *     tick
 * @param timing the node's clock
 * @param lock where the body stood as a thrown weapon was locked, or null
 * @param held whether a wall kept a weapon in the hand that was to leave it: its blows are done
 *     with the hand's own path
 * @param far how much of its way a leap goes, from 0 to 1: less if a wall or a drop is ahead
 * @param hurt whether this action has hurt anybody
 * @param passed which way the step of a node with a pass goes. Null until that was looked at
 */
public record Run(
        int action,
        Plan plan,
        Ask ask,
        String node,
        int way,
        StepWay steered,
        double start,
        double before,
        double behind,
        Timing timing,
        @Nullable Stand lock,
        boolean held,
        double far,
        boolean hurt,
        @Nullable Passed passed) {
    /**
     * The way past somebody.
     *
     * @param body whom, by the number of the entity, or -1
     * @param way where the body goes, in the world and from where it stood as the way was looked
     *     at. Empty: nobody is passed, and the step is the node's own
     */
    public record Passed(int body, List<Vec3> way) {
        /** Looked at, and the step is the node's own. */
        public static final Passed NONE = new Passed(-1, List.of());

        /** Whether two say the same, as near as a message keeps them. */
        public boolean same(@Nullable Passed other) {
            if (other == null || body != other.body || way.size() != other.way.size()) {
                return false;
            }
            for (int i = 0; i < way.size(); i++) {
                if (way.get(i).distanceToSqr(other.way.get(i)) > 1.0E-4) {
                    return false;
                }
            }
            return true;
        }

        /** Where the body is after so much of the way, from 0 to 1. */
        Vec3 at(double share) {
            double all = 0;
            for (int i = 1; i < way.size(); i++) {
                all += way.get(i).distanceTo(way.get(i - 1));
            }
            double left = all * Math.clamp(share, 0.0, 1.0);
            for (int i = 1; i < way.size(); i++) {
                double part = way.get(i).distanceTo(way.get(i - 1));
                if (left <= part && part > 0) {
                    return way.get(i - 1).lerp(way.get(i), left / part);
                }
                left -= part;
            }
            return way.getLast();
        }
    }

    /** As it was before there were passes. */
    public Run(
            int action,
            Plan plan,
            Ask ask,
            String node,
            int way,
            StepWay steered,
            double start,
            double before,
            double behind,
            Timing timing,
            @Nullable Stand lock,
            boolean held,
            double far,
            boolean hurt) {
        this(
                action, plan, ask, node, way, steered, start, before, behind, timing, lock, held,
                far, hurt, null);
    }

    /**
     * By the first way in whose condition holds, or empty.
     *
     * @param leaps whether there is room for the leap that a run would begin with
     */
    public static Optional<Run> begin(
            int action, Plan plan, Ask ask, double start, Predicate<Run> leaps) {
        List<Graph.WayIn> ways = plan.graph().ways();
        for (int i = 0; i < ways.size(); i++) {
            Graph.WayIn way = ways.get(i);
            Graph.From from = way.from().orElse(null);
            boolean leap = from == Graph.From.LEAP;
            boolean direction =
                    from == Graph.From.BACK && ask.held().along() == StepWay.BACK
                            || from == Graph.From.LEFT && ask.held().across() == StepWay.LEFT
                            || from == Graph.From.RIGHT && ask.held().across() == StepWay.RIGHT;
            if (direction || from == null || ask.from().contains(leap ? Graph.From.GROUND : from)) {
                StepWay steered = steer(plan.node(way.to()), ask.held());
                Run run = at(action, plan, ask, way.to(), i, steered, start, 0, 0, false);
                if (!leap || leaps.test(run)) {
                    return Optional.of(run);
                }
            }
        }
        return Optional.empty();
    }

    /** At the start of any node. The player's game builds what the server told it with this. */
    public static Run at(
            int action,
            Plan plan,
            Ask ask,
            String node,
            int way,
            StepWay steered,
            double start,
            double before,
            double behind,
            boolean hurt) {
        return at(
                action, plan, ask, node, way, steered, start, before, behind, hurt, Momentum.REST);
    }

    private static Run at(
            int action,
            Plan plan,
            Ask ask,
            String node,
            int way,
            StepWay steered,
            double start,
            double before,
            double behind,
            boolean hurt,
            Momentum incoming) {
        // The paid roll is one swing. Its strike follows the whole tumble, even when a
        // server lengthens rolls. Ordinary weapon timing would stretch just the recovery.
        Timing timing;
        var pace = Momentum.settings(plan, node).orElse(null);
        var rules = plan.profile().rules().orElse(null);
        if (rules != null && rules.nodes().get(node).charge().isPresent()) {
            double ticks = plan.node(node).ticks();
            timing = new Timing(List.of(0.0, ticks), List.of(0.0, ticks));
        } else if (response(plan, node, Profile.Response.ROLL) || dodge(plan, node) != null) {
            timing =
                    new Timing(
                            List.of(0.0, plan.node(node).ticks()),
                            List.of(0.0, Math.rint(20 / ask.speed())));
        } else if (pace != null && !pace.curve().isEmpty()) {
            timing = pace.clock(incoming, ask.mirrored()).behind(behind);
        } else {
            timing =
                    Timing.of(
                                    plan.node(node),
                                    plan.graph().clock(),
                                    ask.speed(),
                                    before * ask.tempo())
                            .behind(behind);
        }
        if (ask.tempo() != 1)
            timing =
                    new Timing(
                            timing.file(),
                            timing.real().stream().map(t -> t / ask.tempo()).toList());
        Run run =
                new Run(
                        action, plan, ask, node, way, steered, start, before, behind, timing, null,
                        false, 1, hurt);
        var arc = run.ballistic();
        return arc == null ? run : run.flying(arc.descent(0));
    }

    /** Of two keys at once the one to the side counts, as with today's attacks. */
    private static StepWay steer(Graph.Node node, Steering held) {
        if (node.steer().containsKey(held.across())) {
            return held.across();
        }
        return node.steer().containsKey(held.along()) ? held.along() : StepWay.NONE;
    }

    private static @Nullable Dodge dodge(Plan plan, String node) {
        var rules = plan.profile().rules().orElse(null);
        return rules == null ? null : rules.nodes().get(node).dodge().orElse(null);
    }

    /** Each lap keeps its predecessor for samples just before the fractional seam. */
    public boolean sameVisit(Run other) {
        return action == other.action
                && node.equals(other.node)
                && plan.id().equals(other.plan.id())
                && (charge() == null || before == other.before);
    }

    public @Nullable Charge charge() {
        var rules = plan.profile().rules().orElse(null);
        return rules == null
                ? plan.graph().charges().get(node)
                : rules.nodes().get(node).charge().orElse(null);
    }

    public @Nullable Dodge dodge() {
        return dodge(plan, node);
    }

    public org.joml.Quaterniond rotation(double time) {
        return dodge().rotation(tick(time) / part().ticks(), ask.mirrored());
    }

    public boolean perfectDodge() {
        return response(Profile.Response.PERFECT_DODGE)
                || response(Profile.Response.PERFECT_DODGE_LEFT)
                || response(Profile.Response.PERFECT_DODGE_RIGHT);
    }

    public boolean response(Profile.Response kind) {
        return response(plan, node, kind);
    }

    private static boolean response(Plan plan, String node, Profile.Response kind) {
        var rules = plan.profile().rules().orElse(null);
        if (rules == null) return false;
        var target = rules.binding().responses().get(kind);
        return target != null && target.graph().equals(plan.id()) && target.node().equals(node);
    }

    /** By a link: a new action. */
    public Run linked(String to, Steering held, double at) {
        return at(action + 1, plan, ask, to, -1, steer(plan.node(to), held), at, 0, 0, false);
    }

    /** A profile chooses the graph and catch anew. Keep file times absolute within the node. */
    public Run linked(Plan next, Ask wish, String to, double at, double clip, boolean auto) {
        return catchAt(
                auto ? action : action + 1,
                next,
                wish,
                to,
                at,
                clip,
                auto ? before + at - start : 0,
                // An accelerating orbit earns each additional lap independently.
                auto
                        && hurt
                        && !(next.id().toString().equals("sketch:scythe")
                                && (to.startsWith("wide_left") || to.startsWith("wide_right"))),
                Momentum.at(this, at));
    }

    public static Run opening(int action, Plan plan, Ask ask, String to, double at, double clip) {
        return catchAt(action, plan, ask, to, at, clip, 0, false, Momentum.REST);
    }

    private static Run catchAt(
            int action,
            Plan next,
            Ask wish,
            String to,
            double at,
            double clip,
            double elapsed,
            boolean hurt,
            Momentum incoming) {
        Graph.Node part = next.node(to);
        Run result =
                at(
                        action,
                        next,
                        wish,
                        to,
                        -1,
                        steer(part, wish.held()),
                        at,
                        elapsed,
                        0,
                        hurt,
                        incoming);
        double offset = clip - part.from();
        if (offset == 0) return result;
        Timing clock = result.timing();
        double skip = clock.real(offset);
        List<Double> file = new ArrayList<>(List.of(offset));
        List<Double> real = new ArrayList<>(List.of(0.0));
        for (int i = 1; i < clock.file().size(); i++) {
            if (clock.file().get(i) > offset) {
                file.add(clock.file().get(i));
                real.add(clock.real().get(i) - skip);
            }
        }
        return new Run(
                result.action(),
                next,
                wish,
                to,
                -1,
                result.steered(),
                at,
                elapsed,
                0,
                new Timing(List.copyOf(file), List.copyOf(real)),
                null,
                false,
                1,
                result.hurt());
    }

    /**
     * By a landing: the same action goes on. If both nodes are parts of one clip and the landing
     * came early, the blade doesn't jump. It runs through what is left of the clip in a tick.
     */
    public Run landed(String to, double at) {
        Graph.Node next = plan.node(to);
        double left = next.from() - part().from() - tick(at);
        double behind = next.clip().equals(part().clip()) ? Math.max(0, left) : 0;
        double took = before + at - start;
        return at(
                action,
                plan,
                ask,
                to,
                -1,
                StepWay.NONE,
                at,
                took,
                behind,
                hurt,
                Momentum.at(this, at));
    }

    public Run locked(Stand at) {
        return new Run(
                action, plan, ask, node, way, steered, start, before, behind, timing, at, held, far,
                hurt, passed);
    }

    public Run reaching(double part) {
        return new Run(
                action, plan, ask, node, way, steered, start, before, behind, timing, lock, held,
                part, hurt, passed);
    }

    public Run kept() {
        return new Run(
                action, plan, ask, node, way, steered, start, before, behind, timing, lock, true,
                far, hurt, passed);
    }

    public Run struck() {
        return new Run(
                action, plan, ask, node, way, steered, start, before, behind, timing, lock, held,
                far, true, passed);
    }

    /** With the way that its step goes, once that was looked at. */
    public Run passing(Passed way) {
        return new Run(
                action, plan, ask, node, way(), steered, start, before, behind, timing, lock, held,
                far, hurt, way);
    }

    /** Whether the step goes past somebody. */
    public boolean passes() {
        return passed != null && !passed.way.isEmpty();
    }

    /**
     * How far the step has taken a passing body by a moment, in the world: it goes as much of its
     * way as the node's own step has gone of its own by then.
     */
    public Vec3 passedBy(double time) {
        List<Graph.Place> step = part().step();
        double all = 0;
        double gone = 0;
        double tick = tick(time);
        var beside = part().pass().flatMap(Graph.Pass::beside);
        if (beside.isPresent() && perfectDodge() && passed.way.size() == 3) {
            double cross = beside.get().tick();
            Vec3 middle = passed.way.get(1);
            if (tick <= cross)
                return middle.scale(
                        Math.clamp(
                                (tick - part().departure()) / (cross - part().departure()),
                                0.0,
                                1.0));
            // Keep the second blade beside the target as it comes around, then push away.
            double leave = Math.clamp((tick - cross) / (part().arrival() - cross), 0.0, 1.0);
            return middle.lerp(passed.way.getLast(), leave * leave * leave);
        }
        for (int i = 1; i < step.size(); i++) {
            Graph.Place from = step.get(i - 1);
            Graph.Place to = step.get(i);
            double part = to.at().subtract(from.at()).horizontalDistance();
            all += part;
            gone += part * Math.clamp((tick - from.tick()) / (to.tick() - from.tick()), 0.0, 1.0);
        }
        return passed.at(all == 0 ? 1 : gone / all);
    }

    public Graph.Node part() {
        return plan.node(node);
    }

    /** What carries the body in this node. */
    public List<Graph.Place> step() {
        if (passes()) {
            return part().step();
        }
        if (steered != StepWay.NONE) {
            return part().steer().get(steered);
        }
        List<Graph.Place> own = way < 0 ? List.of() : plan.graph().ways().get(way).step();
        return own.isEmpty() ? part().step() : own;
    }

    /** The node's own tick at a moment. Below 0 while an early landing is made up for. */
    public double tick(double time) {
        return timing.file(time - start);
    }

    /** The moment of one of the node's own ticks. */
    public double time(double tick) {
        return start + timing.real(tick);
    }

    /** When the node is over. */
    public double end() {
        double end = start + timing.length();
        if (plan.profile().rules().isPresent()) {
            for (var exit : plan.profile().rules().orElseThrow().nodes().get(node).exits()) {
                if (exit.on() == Profile.Request.AUTO && exit.yieldAt() > part().ticks())
                    return end + (exit.yieldAt() - part().ticks());
            }
        }
        return end;
    }

    /**
     * Where the step has taken the body by a moment, from where the node began: x left, z forward.
     * A left-handed body steps to the other side too, but where a key was held, the key counts.
     */
    public Vec3 stepped(double time) {
        Entry entry = entry();
        return entry.approach() == 0
                ? drawn(time)
                : drawn(time).add(0, 0, entry.approach() * entry.share(time - start));
    }

    /** How the body gets into this node. Only the first one of a move has a way in. */
    public Entry entry() {
        return way < 0 ? Entry.NONE : ask.entry();
    }

    /** Whether nothing can hurt anybody before the body has got into the move. */
    public boolean entersInTime() {
        double ready = start + entry().ticks() - 1.0E-6;
        return end() >= ready
                && part().blows().stream().allMatch(blow -> time(blow.at().first()) >= ready)
                && part().thrown()
                        .map(thrown -> time(thrown.lock().orElse(thrown.leave())) >= ready)
                        .orElse(true)
                && part().flight().map(flight -> time(flight.launch()) >= ready).orElse(true);
    }

    public @Nullable Ballistic ballistic() {
        return step() == part().step() ? part().stride().ballistic().orElse(null) : null;
    }

    public @Nullable AirPhase airPhase() {
        return step() == part().step() ? part().stride().airPhase().orElse(null) : null;
    }

    public Run flying(double duration) {
        return retimed(part().stride().ballistic().orElseThrow().clock(timing, duration));
    }

    public Run retimed(Timing clock) {
        return new Run(
                action, plan, ask, node, way, steered, start, before, behind, clock, lock, held,
                far, hurt, passed);
    }

    public boolean inFlight(double from, double to) {
        var arc = ballistic();
        return arc != null && to > time(arc.launch().tick()) && from < time(arc.landing());
    }

    public boolean airStep() {
        return lifts() || ballistic() != null;
    }

    public boolean lifts() {
        return !part().stride().lift().isEmpty() && step() == part().step();
    }

    /** First key of the last airborne arc overlapping this interval, or -1 on a rest. */
    public int arc(double from, double to) {
        if (!lifts()) return -1;
        var lift = part().stride().lift();
        int i = lift.size() - 1;
        while (i > 0) {
            Graph.Height next = lift.get(i);
            if (time(next.tick()) <= from) break;
            Graph.Height previous = lift.get(--i);
            if (time(previous.tick()) < to && (previous.blocks() > 0 || next.blocks() > 0)) {
                while (i > 0 && lift.get(i).blocks() > 0) i--;
                return i;
            }
        }
        return -1;
    }

    public boolean inheritsSpeed() {
        return part().stride().inheritSpeed() && step() == part().step();
    }

    public Graph.Node landingNode() {
        return part().flight().map(f -> plan.node(f.to())).orElse(part());
    }

    private Vec3 drawn(double time) {
        List<Graph.Place> step = step();
        Vec3 at = step.isEmpty() ? Vec3.ZERO : place(step, tick(time));
        var arc = ballistic();
        if (arc != null) {
            double elapsed = Math.min(time, time(arc.landing())) - time(arc.launch().tick());
            if (elapsed > 0) at = at.add(arc.position(elapsed));
        }
        if (lifts()) {
            Graph.Step stride = part().stride();
            at =
                    new Vec3(
                            at.x,
                            stride.height(tick(time)) - stride.lift().getFirst().blocks(),
                            at.z);
        }
        if (far < 1 && part().flight().isPresent()) {
            // Only the way through the air gets shorter, and not less high.
            Vec3 launch = place(step, Math.min(tick(time), part().flight().get().launch()));
            Vec3 less = launch.lerp(at, far);
            at = new Vec3(less.x, at.y, less.z);
        }
        return ask.mirrored() && steered == StepWay.NONE ? new Vec3(-at.x, at.y, at.z) : at;
    }

    private static Vec3 place(List<Graph.Place> step, double tick) {
        int i = Graph.after(step, tick);
        if (i == 0) return step.getFirst().at();
        if (i == step.size()) return step.getLast().at();
        Graph.Place last = step.get(i - 1);
        Graph.Place next = step.get(i);
        double part = (tick - last.tick()) / (next.tick() - last.tick());
        return last.at().lerp(next.at(), part);
    }

    /** The path that a track follows in this run, or null if there is none. */
    @Nullable
    public Track track(String name) {
        Graph.Throw thrown = part().thrown().orElse(null);
        boolean hand = held && thrown != null && thrown.track().equals(name);
        return plan.track(node, hand ? thrown.hand().track() : name);
    }

    /** Where the grip of a track is and how it is turned, as the file has it: from the feet. */
    public Track.Pose pose(String track, double time) {
        return track(track).at(part().from() + tick(time));
    }

    /**
     * Where a point fixed to a track is in the world. The sweep, the drawn weapon and its trail all
     * ask here.
     *
     * @param fixed from the grip, with z along the blade and already as long as the weapon
     * @param body where the body stands at that moment
     */
    public Vec3 world(String track, Vec3 fixed, Stand body, double time) {
        return world(track, pose(track, time).point(fixed), body, time);
    }

    private Vec3 world(String track, Vector3d p, Stand body, double time) {
        if (ask.mirrored()) {
            p.x = -p.x;
        }
        if (dodge() != null) rotation(time).transform(p.sub(0, .9, 0)).add(0, .9, 0);
        boolean locked =
                lock != null
                        && plan.flies(part(), track)
                        && tick(time) >= part().thrown().get().lock().orElseThrow();
        return (locked ? lock : body).world(p, part().tilt(), plan.graph().shoulders());
    }

    /** The same grip-space points for spacing and contact. */
    public List<Vec3> edge(Graph.Blow blow) {
        double length = ask.length(plan.side(part(), blow));
        var points = plan.edge(blow);
        if (length == 1) return points;
        if (plan.profile().rules().isPresent())
            return points.stream().map(p -> p.scale(length)).toList();
        return points.stream().map(p -> new Vec3(p.x, p.y, p.z * length)).toList();
    }

    /** The edge of a blow in the world, point by point. */
    public List<Vec3> edge(Graph.Blow blow, Stand body, double time) {
        Track.Pose pose = pose(blow.track(), time);
        return edge(blow).stream()
                .map(p -> world(blow.track(), pose.point(p), body, time))
                .toList();
    }
}
