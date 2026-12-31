package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import io.github.virtuouz.slop.combat.impl.move.net.GroundMessage;
import io.github.virtuouz.slop.combat.impl.move.net.MoveHeader;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * When a run that the server tells of began, on this game's own clock. Messages come unevenly, and
 * a blade must not jump for it: where the last run says when the next one is due, that counts, and
 * what is off goes a little with each node.
 */
public final class RunClock {
    /** Further off than this is no uneven line any more. */
    private static final double ASTRAY = 3;

    private static final double PART = 0.25;
    private static final double MOST = 0.5;

    private SnapshotMessage latest;
    private Visit ended;
    private Visit showing;
    private double origin;

    /** Both player views start from the same visit. A delayed update cannot rewind its blade. */
    public Optional<Run> display(Function<ResourceLocation, Optional<Plan>> plans, long now) {
        if (latest == null || latest.active().isEmpty()) return Optional.empty();
        Visit visit = latest.header().visit();
        if (visit.equals(ended)) return Optional.empty();
        var active = latest.active().get();
        double received = now - latest.tick();
        origin = visit.equals(showing) ? Math.min(origin, received) : received;
        showing = visit;
        return restore(active, plans, origin + active.start());
    }

    private record Hit(Visit visit, String blow, @Nullable Integer victim, double landingTime) {}

    private final LinkedHashSet<Hit> hits = new LinkedHashSet<>();

    @Nullable
    public SnapshotMessage latest() {
        return latest;
    }

    static boolean older(MoveHeader a, MoveHeader b) {
        Visit x = a.visit();
        Visit y = b.visit();
        if (x.actor().life() != y.actor().life()) return x.actor().life() < y.actor().life();
        if (x.generation() != y.generation()) return x.generation() < y.generation();
        if (x.action() != y.action()) return x.action() < y.action();
        return x.visit() < y.visit()
                || a.equipment() < b.equipment()
                || a.acknowledged() < b.acknowledged()
                || a.graphAck() < b.graphAck();
    }

    /** An idle snapshot closes the visit too, even if the end packet never arrived. */
    public boolean accept(SnapshotMessage next) {
        Visit visit = next.header().visit();
        if (latest != null
                && (next.equals(latest)
                        || older(next.header(), latest.header())
                        || visit.equals(latest.header().visit()) && next.tick() < latest.tick()))
            return false;
        if (next.active().isPresent()) {
            var active = next.active().get();
            RunMessage run = active.run();
            if (visit.equals(ended)
                    || run.entity() != next.entity()
                    || run.action() != visit.action()
                    || !Prediction.sane(run)
                    || !Double.isFinite(active.offset())
                    || active.timing().real().size() < 2
                    || active.timing().real().size() != active.timing().file().size()
                    || Math.abs(next.tick() - active.start() - run.age()) > 0.001
                    || !(Math.abs(
                                    active.timing().file(next.tick() - active.start())
                                            - active.phase())
                            < 0.001)) return false;
        } else {
            ended = visit;
        }
        latest = next;
        return true;
    }

    public boolean end(Visit visit) {
        if (visit.equals(ended) || latest == null || !visit.equals(latest.header().visit()))
            return false;
        ended = visit;
        return true;
    }

    /** Delayed creature contacts can belong to a preceding visit in the same life. */
    public boolean first(ContactMessage message) {
        var contact = message.contact();
        return first(message.visit().orElseThrow(), contact.blow(), contact.victim(), 0);
    }

    public boolean first(GroundMessage message) {
        // All landings have an empty blow. Two in the same visit can be distinct.
        var hit = message.contact();
        return first(message.visit(), hit.blow(), null, hit.blow().isEmpty() ? hit.time() : 0);
    }

    private boolean first(Visit visit, String blow, @Nullable Integer victim, double landingTime) {
        if (latest == null
                || !latest.header().visit().actor().equals(visit.actor())
                || visit.generation() != latest.header().visit().generation()) return false;
        if (!hits.add(new Hit(visit, blow, victim, landingTime))) return false;
        if (hits.size() > 1024) hits.removeFirst();
        return true;
    }

    /** Pin the server's clock and clip origin on this visit only. */
    public static Optional<Run> restore(
            SnapshotMessage.Active active,
            Function<ResourceLocation, Optional<Plan>> plans,
            double start) {
        RunMessage message = active.run();
        return message.run(plans, start + message.age())
                .map(run -> {
                    Plan plan = run.plan();
                    Graph.Node n = run.part();
                    if (active.offset() != n.from()) {
                        Graph graph = plan.graph();
                        var nodes = new HashMap<>(graph.nodes());
                        nodes.put(
                                run.node(),
                                new Graph.Node(
                                        n.ticks(),
                                        n.clip(),
                                        active.offset(),
                                        n.rest(),
                                        n.turn(),
                                        n.tilt(),
                                        n.rollUntil(),
                                        n.stride(),
                                        n.steer(),
                                        n.links(),
                                        n.flight(),
                                        n.thrown(),
                                        n.blows(),
                                        n.distance(),
                                        n.passing(),
                                        n.impact()));
                        plan =
                                new Plan(
                                        plan.id(),
                                        new Graph(
                                                graph.clock(),
                                                graph.ways(),
                                                graph.edges(),
                                                Map.copyOf(nodes),
                                                graph.shoulders(),
                                                graph.keep(),
                                                graph.buffer()),
                                        plan.paths());
                    }
                    return new Run(
                            run.action(),
                            plan,
                            run.ask(),
                            run.node(),
                            run.way(),
                            run.steered(),
                            start,
                            run.before(),
                            run.behind(),
                            active.timing(),
                            run.lock(),
                            run.held(),
                            run.far(),
                            run.hurt(),
                            run.passed());
                });
    }

    static boolean branch(Run run, RunMessage m) {
        var ask = run.ask();
        return ask.move().equals(m.move())
                && run.node().equals(m.node())
                && run.way() == m.way()
                && run.steered() == m.steered()
                && (float) run.before() == m.before()
                && run.behind() == m.behind()
                && ask.speed() == m.speed()
                && ask.mirrored() == m.mirrored()
                && (float) ask.mainLength() == m.mainLength()
                && (float) ask.offLength() == m.offLength()
                && ask.entry().equals(m.entry());
    }

    /**
     * @param last what this game shows of the same body now
     * @param now this game's time
     */
    public static double start(@Nullable Run last, RunMessage message, double now) {
        double told = now - message.age();
        if (last == null) {
            return told;
        }
        boolean known = last.ask().move().equals(message.move());
        boolean same =
                known && message.action() == last.action() && message.node().equals(last.node());
        double due;
        if (same && !branch(last, message)) return told;
        if (same) {
            due = last.start();
        } else if (known && message.action() == last.action()) {
            due = last.start() + message.before() - last.before();
        } else if (message.joined() || known && message.action() == last.action() + 1) {
            due = last.end();
        } else {
            return told;
        }
        double off = told - due;
        if (Math.abs(off) > ASTRAY) {
            return told;
        }
        return same ? due : due + Math.clamp(off * PART, -MOST, MOST);
    }
}
