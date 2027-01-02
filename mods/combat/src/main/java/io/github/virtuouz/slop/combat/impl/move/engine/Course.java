package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Beat;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Momentum;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Room;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Swept;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Kind;
import io.github.virtuouz.slop.combat.impl.move.hit.Late;
import io.github.virtuouz.slop.combat.impl.move.hit.Sweep;
import io.github.virtuouz.slop.combat.impl.move.hit.WorldField;
import io.github.virtuouz.slop.combat.impl.move.travel.Leap;
import io.github.virtuouz.slop.combat.impl.move.travel.Live;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * One body's move from its start to its end, tick by tick, without a world: what the server runs
 * and what the test traces run.
 */
public final class Course {
    /** An action strikes so many different bodies at most. */
    private static final int MOST_VICTIMS = 16;

    /** Whoever does the move. */
    public interface Striker {
        boolean able(Run run);

        default Run forecast(Run next) {
            return next;
        }

        default Footing sweepFrame(Run run, Footing original) {
            return original;
        }

        default boolean attacking() {
            return false;
        }

        /** Returns whether it hurt. */
        boolean strike(Run run, Graph.Blow blow, Contact contact);

        default void ground(Run run, String blow, Graph.Side side, Sweep.BlockTouch touch) {}

        /** The ways of all blades between two moments of a tick, after those they met. */
        default void swept(List<Swept> ways) {}

        /** See {@link io.github.virtuouz.slop.combat.impl.move.Fighter#beat}. */
        default void beat(Run run, Beat beat, String name) {}
    }

    private final int attacker;
    private Run run;
    @Nullable private End end;

    // A press that counted, and when.
    @Nullable private Graph.Input pressed;
    private double pressedAt;
    private Steering pressedHeld = Steering.NONE;
    private Set<Graph.From> directions = Set.of();
    private double rollAt = Double.POSITIVE_INFINITY;
    // A thrown weapon met a block: it hurts nobody any more.
    private boolean blocked;
    // Whether this node already looked if its loose weapon has room, or its leap.
    private boolean freed;
    private boolean looked;
    private boolean passed;
    private boolean airborneStep;
    private final Set<Graph.Span> grounded = new HashSet<>();
    private final Set<String> struck = new HashSet<>();
    private final Set<Integer> victims = new HashSet<>();

    public Course(int attacker, Run run) {
        this.attacker = attacker;
        this.run = run;
    }

    public Run run() {
        return run;
    }

    /** Why it is over, or null while it runs. */
    @Nullable
    public End end() {
        return end;
    }

    /** A press that counted and led nowhere by the end: it may begin a move anew. Or null. */
    @Nullable
    public Graph.Input unspent() {
        return end == End.DONE ? pressed : null;
    }

    /** Returns whether it counted. Only the first one does. */
    public boolean press(Graph.Input input, Steering held, double now) {
        return press(input, held, now, Set.of());
    }

    boolean press(Graph.Input input, Steering held, double now, Set<Graph.From> directions) {
        if (end != null || pressed != null || now < Rules.open(run) - 1.0E-6) {
            return false;
        }
        pressed = input;
        pressedAt = now;
        pressedHeld = held;
        this.directions = directions;
        return true;
    }

    /** Forgets a press that counted: something else takes its place at the node's end. */
    public void unpress() {
        pressed = null;
    }

    /** Returns when the roll begins, or empty if there won't be one. */
    public OptionalDouble roll(double now) {
        OptionalDouble at = end == null ? Rules.roll(run, now) : OptionalDouble.empty();
        at.ifPresent(time -> rollAt = Math.min(rollAt, time));
        return at;
    }

    boolean rollDue(double at) {
        return rollAt <= at;
    }

    public void stop(End why) {
        if (end == null) {
            end = why;
        }
    }

    /**
     * Before the body moves in a tick: a leap that takes off in it looks where it can go.
     *
     * @param stand where the body stands, with the facing that its steps follow
     */
    public void look(Stand stand, Room room, long tick) {
        Graph.Flight flight = run.part().flight().orElse(null);
        if (end == null && !looked && flight != null && run.time(flight.launch()) < tick) {
            looked = true;
            run = run.reaching(Leap.reach(run, stand, room, Math.max(tick - 1, run.start())));
        }
    }

    /**
     * Before the body moves in a node with a pass for the first time: which way its step goes.
     *
     * @param finder looks at the world, see {@link
     *     io.github.virtuouz.slop.combat.impl.move.travel.Pass}
     */
    public void pass(Function<Run, Run.Passed> finder) {
        if (end == null && !passed && run.part().pass().isPresent()) {
            passed = true;
            run = run.passing(finder.apply(run));
        }
    }

    /** One tick, after the body has moved. Returns whom the blades met, in order. */
    public List<Contact> tick(Footing footing, Field field, Striker striker) {
        return tick(footing, field, striker, null);
    }

    /** The next profile decision. Consume it even if the exit is refused. */
    interface Decisions {
        double due(Run run);

        @Nullable
        Run decide(Run run, double at);
    }

    @FunctionalInterface
    public interface Motion {
        Footing move(Run current, Stand before, double from, double to);
    }

    /** A trial moves only as far as the next decision, then sweeps the accepted path. */
    public List<Contact> tick(
            Footing footing, Field field, Striker striker, @Nullable Motion motion) {
        return tick(footing, field, striker, motion, null);
    }

    /** Pause at a shared boundary until contacts from all actors have run. */
    static final class Slice {
        final Late.Order order;
        Footing path;
        double at;
        double until;
        int transitions;
        boolean planning;

        Slice(Late.Order order, Footing path, Run run) {
            this.order = order;
            this.path = path;
            at = Math.max(path.tick() - 1, run.start());
        }
    }

    List<Contact> tick(
            Footing footing,
            Field field,
            Striker striker,
            @Nullable Motion motion,
            @Nullable Slice slice) {
        List<Contact> met = new ArrayList<>();
        Object actor = field instanceof WorldField world ? world.fighter() : striker;
        Decisions decisions = actor instanceof Decisions policy ? policy : null;
        int transitions = slice == null ? 0 : slice.transitions;
        double now = footing.tick();
        double at = slice == null ? Math.max(now - 1, run.start()) : slice.at;
        while (end == null) {
            if (!striker.able(run)) {
                stop(End.STOPPED);
                break;
            }
            boolean flies = run.part().flight().isPresent();
            double until = Math.min(now, Math.min(rollAt, flies ? now : run.end()));
            double decision =
                    decisions != null
                                    && !flies
                                    && (Rules.trial(run) || run.charge() != null)
                                    && !Double.isFinite(rollAt)
                            ? decisions.due(run)
                            : Double.POSITIVE_INFINITY;
            until = Math.min(until, decision);
            if (until > at) {
                if (motion != null) {
                    until = boundary(at, until);
                    if (slice != null) {
                        if (slice.planning) {
                            slice.transitions = transitions;
                            slice.until = until;
                            break;
                        }
                        until = Math.min(until, slice.until);
                    }
                    footing = motion.move(run, footing.to(), at, until);
                    if (end != null) break;
                    if (run.node().equals("wheel_air")
                            && run.airPhase() == null
                            && field instanceof WorldField world
                            && world.fighter().body().verticalCollision
                            && !footing.ground()
                            && run.tick(at) < 9) {
                        stop(End.STOPPED);
                        break;
                    }
                }
                var air = run.airPhase();
                if (air != null && until == now && air.waiting(run)) {
                    boolean supported =
                            field instanceof WorldField world
                                    ? Travel.supported(world.fighter().body())
                                    : footing.ground();
                    Run next = air.advance(run, at, now, supported);
                    if (next == null) {
                        stop(End.FELL);
                        break;
                    }
                    boolean touched = next != run;
                    run = next;
                    if (touched && run.ballistic() == null) landing(field, striker, footing);
                }
                for (Footing segment : motion == null ? List.of(footing) : footing.segments()) {
                    double stop = motion == null ? until : segment.end();
                    if (run.airStep()) {
                        if ((run.arc(at, stop) >= 0 || run.inFlight(at, stop))
                                && (!segment.ground()
                                        || segment.to().feet().y < segment.from().feet().y)) {
                            airborneStep = true;
                        }
                        if (airborneStep && segment.ground() && landing(field, striker, segment)) {
                            airborneStep = false;
                        }
                    }
                    release(segment, field, stop);
                    beats(striker, at, stop);
                    if (end != null) break;
                    sweep(segment.forSweep(), field, striker, at, stop, met, slice);
                    at = stop;
                    if (end != null) break;
                }
                if (slice != null) {
                    slice.at = at;
                    slice.path = footing;
                    break;
                }
            }
            if (end != null) {
                break;
            }
            if (rollDue(at)) {
                stop(End.ROLLED);
            } else if (decision <= at) {
                if (++transitions > 8) {
                    stop(End.STOPPED);
                    break;
                }
                Run next = decisions.decide(run, at);
                if (next != null) enter(striker, next);
            } else if (motion != null && at < now && (flies || at < run.end())) {
                continue;
            } else if (flies) {
                switch (Rules.landing(run, footing)) {
                    case LANDED -> {
                        landing(field, striker, footing);
                        airborneStep = false;
                        grounded.clear();
                        if (Rules.trial(run)) newVisit(true);
                        if (Live.on() && actor instanceof Fighter fighter)
                            Sync.source(fighter.body(), run)
                                    .row(
                                            Kind.YIELD,
                                            "",
                                            new TraceEvent.Choice(
                                                    "land",
                                                    0,
                                                    List.of(),
                                                    run.plan().id().toString(),
                                                    run.part().flight().orElseThrow().to(),
                                                    ""));
                        run = run.landed(run.part().flight().orElseThrow().to(), now);
                        blocked = false;
                        looked = false;
                        passed = false;
                        freed = false;
                        striker.beat(run, Beat.NODE, run.node());
                    }
                    case MISSED -> stop(End.FELL);
                    case FLYING -> {}
                }
                break;
            } else if (at >= run.end()) {
                if (motion != null && ++transitions > 8) {
                    SlopCombat.LOGGER.warn(
                            "Too many transitions for actor {} at tick {}", attacker, now);
                    stop(End.STOPPED);
                    break;
                }
                follow(striker, actor);
            } else {
                break;
            }
        }
        return met;
    }

    private boolean landing(Field field, Striker striker, Footing footing) {
        if (!(field instanceof WorldField world)) return false;
        var touch = world.landing(run, footing);
        if (touch == null) return false;
        var landing = run.landingNode();
        var side =
                landing.blows().isEmpty()
                        ? Graph.Side.MAIN
                        : run.plan().side(landing, landing.blows().getFirst());
        striker.ground(run, "", side, touch);
        return true;
    }

    private double boundary(double at, double until) {
        if (Momentum.settings(run.plan(), run.node()).isPresent()) {
            for (double corner : run.timing().real()) {
                double time = run.start() + corner;
                if (time > at && time < until) until = time;
            }
        }
        var arc = run.ballistic();
        if (arc != null) {
            until = earlier(at, earlier(at, until, arc.launch().tick()), arc.landing());
            for (var impulse : arc.impulses()) {
                double time = run.time(arc.launch().tick()) + impulse.tick();
                if (time > at && time < until) until = time;
            }
        }
        if (run.lifts()) until = nextKey(at, until, run.part().stride().lift());
        until = nextKey(at, until, run.step());
        for (Graph.Blow blow : run.part().blows()) {
            until = earlier(at, earlier(at, until, blow.at().first()), blow.at().end());
        }
        for (Graph.Turn turn : run.part().turn()) {
            until = earlier(at, earlier(at, until, turn.first()), turn.end());
        }
        Graph.Turn face = run.part().face().orElse(null);
        if (face != null) until = earlier(at, earlier(at, until, face.first()), face.end());
        Graph.Throw thrown = run.part().thrown().orElse(null);
        if (thrown != null) {
            until = earlier(at, earlier(at, until, thrown.leave()), thrown.back());
            if (thrown.lock().isPresent()) until = earlier(at, until, thrown.lock().get());
        }
        Graph.Flight flight = run.part().flight().orElse(null);
        if (flight != null) {
            until = earlier(at, until, flight.launch());
            until = earlier(at, earlier(at, until, flight.land().first()), flight.land().end());
        }
        return until;
    }

    private double nextKey(double at, double until, List<? extends Graph.Timed> keys) {
        // Search on the real clock. Inverting a fractional tick can round past a key.
        int low = 0;
        int high = keys.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (run.time(keys.get(mid).tick()) <= at) low = mid + 1;
            else high = mid;
        }
        return low == keys.size() ? until : Math.min(until, run.time(keys.get(low).tick()));
    }

    private double earlier(double at, double until, double key) {
        double time = run.time(key);
        return time > at && time < until ? time : until;
    }

    private void follow(Striker striker, Object actor) {
        Run next =
                pressed == null
                        ? null
                        : Rules.link(run, pressed, pressedHeld, pressedAt, directions).orElse(null);
        if (next == null) {
            stop(End.DONE);
            return;
        }
        if (Live.on() && actor instanceof Fighter fighter)
            Sync.source(fighter.body(), run)
                    .row(
                            Kind.YIELD,
                            "",
                            new TraceEvent.Choice(
                                    Live.name(pressed),
                                    pressedHeld.code(),
                                    run.hurt() ? List.of("hit") : List.of(),
                                    next.plan().id().toString(),
                                    next.node(),
                                    ""));
        enter(striker, next);
    }

    void enter(Striker striker, Run next) {
        airborneStep = false;
        pressed = null;
        if (Rules.trial(run)) newVisit(next.action() == run.action());
        run = striker.forecast(next);
        blocked = false;
        looked = false;
        passed = false;
        freed = false;
        grounded.clear();
        struck.clear();
        victims.clear();
        striker.beat(run, Beat.NODE, run.node());
    }

    /** Before a weapon leaves the hand: from where, or whether it can at all. */
    private void release(Footing footing, Field field, double until) {
        Graph.Throw thrown = run.part().thrown().orElse(null);
        if (thrown == null) {
            return;
        }
        if (thrown.lock().isPresent()) {
            double lock = run.time(thrown.lock().get());
            if (run.lock() == null && lock <= until) {
                run = run.locked(footing.at(lock));
            }
        } else if (!freed && run.time(thrown.leave()) <= until) {
            freed = true;
            if (!Sweep.free(run, thrown, footing, field)) {
                run = run.kept();
            }
        }
    }

    private void beats(Striker striker, double from, double until) {
        record Due(double time, Beat beat, String name) {}
        List<Due> due = new ArrayList<>();
        run.part()
                .thrown()
                .filter(thrown -> !run.held())
                .ifPresent(thrown -> {
                    due.add(new Due(run.time(thrown.leave()), Beat.LEAVE, thrown.track()));
                    due.add(new Due(run.time(thrown.back()), Beat.BACK, thrown.track()));
                });
        for (Graph.Blow blow : run.part().blows()) {
            if (blow.at().first() < run.tick(run.start())) continue;
            due.add(new Due(run.time(blow.at().first()), Beat.STRIKE, blow.id()));
        }
        due.sort(Comparator.comparingDouble(Due::time));
        for (Due next : due) {
            // A weapon may come back at the very end of its node, everything else begins something.
            boolean now =
                    next.beat == Beat.BACK
                            ? next.time > from && next.time <= until
                            : next.time >= from && next.time < until;
            if (now && end == null) {
                striker.beat(run, next.beat, next.name);
            }
        }
    }

    private void sweep(
            Footing footing,
            Field field,
            Striker striker,
            double from,
            double until,
            List<Contact> met,
            @Nullable Slice slice) {
        footing = striker.sweepFrame(run, footing);
        Graph.Node node = run.part();
        double flying = until;
        if (node.thrown().isPresent() && node.thrown().get().lock().isPresent()) {
            Graph.Throw thrown = node.thrown().get();
            if (!blocked) {
                flying = Sweep.stopped(run, thrown, footing, from, until, field);
                blocked = flying < until;
            } else {
                flying = from;
            }
        }
        if (Rules.trial(run)) {
            Late.Order order = slice == null ? new Late.Order() : slice.order;
            trial(footing, field, striker, from, until, flying, met, order);
            if (slice == null) order.before(until);
            return;
        }
        List<Contact> found = new ArrayList<>();
        List<Ground> touches = new ArrayList<>();
        List<Swept> ways = new ArrayList<>();
        for (Graph.Blow blow : node.blows()) {
            double begin = Math.max(from, run.time(blow.at().first()));
            boolean flies = run.plan().flies(node, blow.track());
            double stop = Math.min(flies ? flying : until, run.time(blow.at().end()));
            if (begin < stop) {
                ways.add(new Swept(run, blow, footing, begin, stop));
                var result =
                        Sweep.trace(
                                attacker,
                                run,
                                blow,
                                footing,
                                begin,
                                stop,
                                field,
                                id -> !struck.contains(blow.id() + "/" + id),
                                !grounded.contains(blow.at()));
                found.addAll(result.contacts());
                if (result.ground() != null) touches.add(new Ground(blow, result.ground()));
            }
        }
        touches.sort(Comparator.comparingDouble(hit -> hit.touch.time()));
        int next = 0;
        found.sort(Comparator.comparingDouble(Contact::time).thenComparingInt(Contact::victim));
        for (Contact contact : found) {
            while (next < touches.size() && touches.get(next).touch.time() <= contact.time()) {
                Ground hit = touches.get(next++);
                ground(striker, run, hit.blow, hit.touch);
            }
            if (!victims.contains(contact.victim()) && victims.size() >= MOST_VICTIMS) {
                continue;
            }
            if (!striker.able(run)) {
                stop(End.STOPPED);
                return;
            }
            // Noted before anything else happens: what the hit sets off may ask again.
            victims.add(contact.victim());
            struck.add(contact.blow() + "/" + contact.victim());
            met.add(contact);
            Graph.Blow blow =
                    node.blows().stream()
                            .filter(b -> b.id().equals(contact.blow()))
                            .findFirst()
                            .orElseThrow();
            if (striker.strike(run, blow, contact)) {
                run = run.struck();
            }
            if (end != null) {
                return;
            }
        }
        while (next < touches.size()) {
            Ground hit = touches.get(next++);
            ground(striker, run, hit.blow, hit.touch);
        }
        if (!ways.isEmpty()) {
            striker.swept(ways);
        }
    }

    private record Ground(Graph.Blow blow, Sweep.BlockTouch touch) {}

    private void ground(Striker striker, Run current, Graph.Blow blow, Sweep.BlockTouch touch) {
        if (grounded.add(blow.at()))
            striker.ground(current, blow.id(), current.plan().side(current.part(), blow), touch);
    }

    // Shaft touches are provisional until the last blade sweep of the same blow.
    private final Map<String, Map<Integer, Contact>> handles = new LinkedHashMap<>();

    private List<Contact> contacts(
            Graph.Blow blow,
            Footing footing,
            Field field,
            double begin,
            double stop,
            Sweep.Result result) {
        boolean shaft = blow.edge().equals("haft") && blow.id().startsWith("haft_");
        if (!shaft
                && (!run.plan().id().toString().equals("sketch:scythe")
                        || !run.plan().graph().edges().containsKey("haft")
                        || !blow.track().equals("main"))) return result.contacts();
        // Hammer supplies a grouped shaft blow with its own sound and credit.
        // Scythe supplies a secondary surface on the same blow.
        var primary = shaft ? List.<Contact>of() : result.contacts();
        var pending = handles.computeIfAbsent(blow.id(), ignored -> new LinkedHashMap<>());
        if (shaft) {
            for (var hit : result.contacts())
                if (pending.size() < MOST_VICTIMS)
                    pending.putIfAbsent(field.owner(hit.victim()), hit);
        } else if (begin < result.stop()) {
            var handle =
                    new Graph.Blow(
                            blow.id(),
                            blow.at(),
                            blow.track(),
                            "haft",
                            .05,
                            blow.damage(),
                            blow.stagger(),
                            blow.interrupts(),
                            blow.cue());
            for (var hit :
                    Sweep.find(
                            attacker,
                            run,
                            handle,
                            footing,
                            begin,
                            result.stop(),
                            field,
                            id -> true))
                if (pending.size() < MOST_VICTIMS)
                    pending.putIfAbsent(field.owner(hit.victim()), hit);
        }
        if (stop < run.time(blow.at().end()) && result.stop() == stop) return primary;
        handles.remove(blow.id());
        var all = new ArrayList<>(primary);
        for (var edge : primary) pending.remove(field.owner(edge.victim()));
        // Earlier blade contacts already own the visit reservation for this victim.
        for (var hit : pending.values()) {
            all.add(
                    new Contact(
                            attacker,
                            hit.action(),
                            hit.blow(),
                            hit.side(),
                            Math.nextDown(result.stop()),
                            hit.victim(),
                            hit.place(),
                            hit.normal(),
                            shaft ? hit.power() : .5));
        }
        return all;
    }

    private Late.Visit visit;
    private Set<String> stopped = Set.of();

    private void newVisit(boolean continuation) {
        handles.clear();
        visit = continuation && visit != null ? visit.continuation() : null;
        stopped = Set.of();
    }

    private void trial(
            Footing footing,
            Field field,
            Striker striker,
            double from,
            double until,
            double flying,
            List<Contact> met,
            Late.Order order) {
        if (visit == null) visit = new Late.Visit();
        WorldField world = field instanceof WorldField w ? w : null;
        List<Swept> ways = new ArrayList<>();
        for (Graph.Blow blow : run.part().blows()) {
            // Decide at sweep time. A late hit can settle after the key went up.
            if (run.dodge() != null
                    && run.dodge().optional().contains(blow.id())
                    && !striker.attacking()) continue;
            if (stopped.contains(blow.id())) continue;
            double begin = Math.max(from, run.time(blow.at().first()));
            boolean flies = run.plan().flies(run.part(), blow.track());
            double stop = Math.min(flies ? flying : until, run.time(blow.at().end()));
            if (begin >= stop) continue;

            var result =
                    Sweep.trace(
                            attacker,
                            run,
                            blow,
                            footing,
                            begin,
                            stop,
                            field,
                            id -> true,
                            !grounded.contains(blow.at()));
            var way = new Swept(run, blow, footing, begin, result.stop());
            if (result.stop() < stop) {
                if (stopped.isEmpty()) stopped = new HashSet<>();
                stopped.add(blow.id());
                order.add(
                        way,
                        attacker,
                        result.stop(),
                        0,
                        0,
                        0,
                        false,
                        () -> {
                            if (end == null && striker.able(run)) {
                                if (result.ground() != null)
                                    ground(striker, way.run(), blow, result.ground());
                                if (world == null) return;
                                if (Live.on())
                                    Sync.source(world.fighter().body(), way.run())
                                            .sweep(
                                                    Kind.SOLID,
                                                    way.run(),
                                                    blow,
                                                    null,
                                                    null,
                                                    result.stop());
                                if (world.fighter() instanceof PlayerMoves.Body player
                                        && player.facts != null) {
                                    player.facts.record(Profile.Condition.WALL);
                                    player.facts.weaponStop(way.run());
                                }
                            }
                        });
            }
            var candidates = contacts(blow, footing, field, begin, stop, result);
            if (begin >= result.stop() && !result.splashes() && candidates.isEmpty()) continue;
            if (world != null && !(world.fighter().body() instanceof Player)) {
                Late.save(world, way, visit, result, order);
            } else if (begin < result.stop()) ways.add(way);
            for (Contact contact : candidates) {
                int part = contact.victim();
                int owner = field.owner(part);
                order.add(
                        way,
                        attacker,
                        contact.time(),
                        0,
                        owner,
                        part,
                        true,
                        () -> {
                            if (end != null) return;
                            if (!striker.able(run)) {
                                stop(End.STOPPED);
                                return;
                            }
                            if (world != null
                                    && (!world.eligible(part) || world.owner(part) != owner))
                                return;
                            if (!visit.reserve(run, blow, owner)) return;
                            met.add(contact);
                            if (striker.strike(run, blow, contact)) run = run.struck();
                        });
            }
        }
        if (!ways.isEmpty()) striker.swept(ways);
    }
}
