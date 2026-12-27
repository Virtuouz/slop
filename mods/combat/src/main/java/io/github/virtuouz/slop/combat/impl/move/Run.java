package io.github.virtuouz.slop.combat.impl.move;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import java.util.List;
import java.util.Optional;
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
 * @param timing the node's clock
 * @param lock where the body stood as a thrown weapon was locked, or null
 * @param hurt whether this action has hurt anybody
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
        Timing timing,
        @Nullable Stand lock,
        boolean hurt) {
    /** By the first way in whose condition holds, or empty. */
    public static Optional<Run> begin(int action, Plan plan, Ask ask, double start) {
        List<Graph.WayIn> ways = plan.graph().ways();
        for (int i = 0; i < ways.size(); i++) {
            Graph.WayIn way = ways.get(i);
            if (way.from().isEmpty() || ask.from().contains(way.from().get())) {
                StepWay steered = steer(plan.node(way.to()), ask.held());
                return Optional.of(at(action, plan, ask, way.to(), i, steered, start, 0, false));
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
            boolean hurt) {
        Timing timing = Timing.of(plan.node(node), plan.graph().clock(), ask.speed(), before);
        return new Run(action, plan, ask, node, way, steered, start, before, timing, null, hurt);
    }

    /** Of two keys at once the one to the side counts, as with today's attacks. */
    private static StepWay steer(Graph.Node node, Steering held) {
        if (node.steer().containsKey(held.across())) {
            return held.across();
        }
        return node.steer().containsKey(held.along()) ? held.along() : StepWay.NONE;
    }

    /** By a link: a new action. */
    public Run linked(String to, Steering held, double at) {
        return at(action + 1, plan, ask, to, -1, steer(plan.node(to), held), at, 0, false);
    }

    /** By a landing: the same action goes on. */
    public Run landed(String to, double at) {
        return at(action, plan, ask, to, -1, StepWay.NONE, at, before + at - start, hurt);
    }

    public Run locked(Stand at) {
        return new Run(action, plan, ask, node, way, steered, start, before, timing, at, hurt);
    }

    public Run struck() {
        return new Run(action, plan, ask, node, way, steered, start, before, timing, lock, true);
    }

    public Graph.Node part() {
        return plan.node(node);
    }

    /** What carries the body in this node. */
    public List<Graph.Place> step() {
        if (steered != StepWay.NONE) {
            return part().steer().get(steered);
        }
        List<Graph.Place> own = way < 0 ? List.of() : plan.graph().ways().get(way).step();
        return own.isEmpty() ? part().step() : own;
    }

    /** The node's own tick at a moment. */
    public double tick(double time) {
        return timing.file(time - start);
    }

    /** The moment of one of the node's own ticks. */
    public double time(double tick) {
        return start + timing.real(tick);
    }

    /** When the node is over. */
    public double end() {
        return start + timing.length();
    }

    /**
     * Where the step has taken the body by a moment, from where the node began: x left, z forward.
     * A left-handed body steps to the other side too, but where a key was held, the key counts.
     */
    public Vec3 stepped(double time) {
        List<Graph.Place> step = step();
        if (step.isEmpty()) {
            return Vec3.ZERO;
        }
        double tick = tick(time);
        Graph.Place last = step.getFirst();
        Vec3 at = step.getLast().at();
        for (Graph.Place next : step) {
            if (next.tick() > tick) {
                double part = (tick - last.tick()) / (next.tick() - last.tick());
                at = last.at().lerp(next.at(), Math.clamp(part, 0.0, 1.0));
                break;
            }
            last = next;
        }
        return ask.mirrored() && steered == StepWay.NONE ? new Vec3(-at.x, at.y, at.z) : at;
    }

    /** Where the grip of a track is and how it is turned, as the file has it: from the feet. */
    public Track.Pose pose(String track, double time) {
        return plan.track(node, track).at(part().from() + tick(time));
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
        boolean locked =
                lock != null
                        && part().thrown().filter(t -> t.track().equals(track)).isPresent()
                        && tick(time) >= part().thrown().get().lock();
        return (locked ? lock : body).world(p, part().tilt());
    }

    /** The edge of a blow in the world, point by point. */
    public List<Vec3> edge(Graph.Blow blow, Stand body, double time) {
        double length = ask.length(plan.side(part(), blow));
        Track.Pose pose = pose(blow.track(), time);
        return plan.edge(blow).stream()
                .map(p ->
                        world(
                                blow.track(),
                                pose.point(new Vec3(p.x, p.y, p.z * length)),
                                body,
                                time))
                .toList();
    }
}
