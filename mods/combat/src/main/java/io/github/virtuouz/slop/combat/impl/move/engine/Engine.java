package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Beat;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.GroundContact;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Swept;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Kind;
import io.github.virtuouz.slop.combat.impl.move.hit.Late;
import io.github.virtuouz.slop.combat.impl.move.hit.Sweep;
import io.github.virtuouz.slop.combat.impl.move.hit.WorldField;
import io.github.virtuouz.slop.combat.impl.move.travel.Crowd;
import io.github.virtuouz.slop.combat.impl.move.travel.Leap;
import io.github.virtuouz.slop.combat.impl.move.travel.Live;
import io.github.virtuouz.slop.combat.impl.move.travel.Pass;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import io.github.virtuouz.slop.combat.impl.move.travel.Walk;
import io.github.virtuouz.slop.combat.impl.move.travel.WorldRoom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * All moves that run on the server. Each tick, in this order: whether it goes on, the movement,
 * whom the blades met, and what comes next. Only on the server's thread.
 */
public final class Engine {
    private static final Map<UUID, Active> ACTIVE = new LinkedHashMap<>();

    /** A creature's move that just ran its course, while its own mod hears of that. */
    @Nullable private static Active ending;

    private static long completed = -1;

    private Engine() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick(server.getTickCount()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            completed = -1;
            ACTIVE.clear();
            Late.clear();
            GuardReply.clear();
        });
    }

    private static final class Active implements Course.Striker {
        final Fighter fighter;
        final Course course;
        final Level level;
        final Late.Met players = new Late.Met();
        Stand stand;

        Active(Fighter fighter, Run run) {
            this.fighter = fighter;
            course = new Course(fighter.body().getId(), run);
            stand = Travel.stand(fighter.body());
            level = fighter.body().level();
        }

        @Override
        public Footing sweepFrame(Run run, Footing original) {
            if (!run.plan().id().getPath().startsWith("battle_axe/")) return original;
            return io.github.virtuouz.slop.combat.impl.weapon.Wounds.sweep(
                    fighter.body(), original);
        }

        @Override
        public boolean attacking() {
            return fighter instanceof PlayerMoves.Body player && player.cutting();
        }

        @Override
        public Run forecast(Run next) {
            return Travel.forecast(next, fighter.body());
        }

        @Override
        public boolean able(Run run) {
            // Places in another dimension have nothing to do with those here.
            return fighter.body().level() == level && Engine.able(fighter, run);
        }

        @Override
        public void beat(Run run, Beat beat, String name) {
            if (Live.on()) {
                if (beat == Beat.NODE) Sync.entered(fighter.body(), run);
                else if (beat == Beat.STRIKE) {
                    for (var blow : run.part().blows())
                        if (blow.id().equals(name))
                            Sync.source(fighter.body(), run)
                                    .sweep(
                                            Kind.ACTIVE,
                                            run,
                                            blow,
                                            null,
                                            null,
                                            run.time(blow.at().first()));
                } else
                    Sync.source(fighter.body(), run)
                            .node(Kind.MILESTONE, run, "", Live.name(beat), now(fighter.body()));
            }
            fighter.beat(run, beat, name);
        }

        @Override
        public void ground(Run run, String blow, Graph.Side side, Sweep.BlockTouch touch) {
            var body = fighter.body();
            Sync.ground(body, run, GroundContact.at(body, run, blow, side, touch));
        }

        @Override
        public boolean strike(Run run, Graph.Blow blow, Contact contact) {
            Entity victim = victim(contact.victim());
            return Sync.strike(fighter, run, blow, contact, victim);
        }

        @Override
        public void swept(List<Swept> ways) {
            if (!(fighter.body() instanceof Player)) {
                Late.swept(fighter, ways, players, now(fighter.body()));
            }
        }

        // Also finds the parts of a dragon, as vanilla's own attacks do.
        @SuppressWarnings("deprecation")
        private Entity victim(int id) {
            return ((net.minecraft.server.level.ServerLevel) fighter.body().level())
                    .getEntityOrPart(id);
        }
    }

    private static boolean able(Fighter fighter, Run run) {
        LivingEntity body = fighter.body();
        return body.isAlive() && !body.isRemoved() && !Knockdown.active(body) && fighter.able(run);
    }

    /** Where this body's last move ended just now, or null. */
    @Nullable
    private static Active before(LivingEntity body) {
        return ending != null && ending.fighter.body() == body ? ending : null;
    }

    /**
     * Begins a move from its first node. A creature that does so as its last one ends goes on
     * exactly there, in the middle of the tick.
     *
     * @param action higher than the fighter's last one
     * @return what runs now, or empty if there is no such move, no way into it, or one runs already
     */
    public static Optional<Run> start(Fighter fighter, int action, Ask ask) {
        return attack(fighter, action, ask, null, null, 0);
    }

    static Optional<Run> attack(
            Fighter fighter,
            int action,
            Ask ask,
            @Nullable Graph.Input input,
            @Nullable Rules.Movement movement,
            double phase) {
        LivingEntity body = fighter.body();
        if (body.level().isClientSide() || ACTIVE.containsKey(body.getUUID())) {
            return Optional.empty();
        }
        Active last = before(body);
        double begins = last == null ? now(body) : last.course.run().end();
        return MoveData.plan(body.level().registryAccess(), ask.move())
                .flatMap(plan -> {
                    Predicate<Run> room =
                            run -> Leap.room(run, Travel.stand(body), new WorldRoom(body));
                    return body instanceof Player player && movement != null
                            ? Rules.begin(player, movement, input, action, plan, ask, begins, room)
                            : Run.begin(action, plan, ask, begins, room);
                })
                .map(run -> run.charge() == null ? run : Rules.resume(run, action, phase))
                .filter(Run::entersInTime)
                .filter(begun -> start(fighter, begun));
    }

    /**
     * Goes on where a move ended a moment ago: with what {@link Rules#link} made of its last run.
     * The body was free in between, so the run faces where it looks now, as a new move does.
     *
     * @return false if one runs already or the fighter can't
     */
    public static boolean start(Fighter fighter, Run run) {
        LivingEntity body = fighter.body();
        if (body.level().isClientSide()
                || ACTIVE.containsKey(body.getUUID())
                || body instanceof ServerPlayer player && Walk.recovering(player) != null
                || !able(fighter, run)) {
            return false;
        }
        run = Travel.forecast(run, body);
        Active active = new Active(fighter, run);
        ACTIVE.put(body.getUUID(), active);
        Footing footing = new Footing(now(body), active.stand, active.stand, body.onGround());
        Sync.changed(fighter, run, footing, before(body) != null);
        if (Live.on()) Sync.entered(body, run);
        fighter.beat(run, Beat.NODE, run.node());
        if (run.start() < now(body) && ACTIVE.get(body.getUUID()) == active) {
            // What is left of the tick in which the last move ended.
            after(active, run, footing);
        }
        return true;
    }

    public static boolean replying(LivingEntity body) {
        Active active = ACTIVE.get(body.getUUID());
        return active != null
                && active.fighter instanceof GuardReply
                && active.fighter.body() == body;
    }

    /** What this body does now. */
    public static Optional<Run> of(LivingEntity body) {
        return Optional.ofNullable(ACTIVE.get(body.getUUID())).map(active -> active.course.run());
    }

    /** Where this body stands in its move and which way the move faces. */
    public static Optional<Stand> standing(LivingEntity body) {
        return Optional.ofNullable(ACTIVE.get(body.getUUID())).map(active -> active.stand);
    }

    /** Returns whether the press counted. */
    public static boolean press(LivingEntity body, Graph.Input input, Steering held) {
        Active active = ACTIVE.get(body.getUUID());
        return active != null && active.course.press(input, held, now(body), directions(body));
    }

    private static java.util.Set<Graph.From> directions(LivingEntity body) {
        return body instanceof ServerPlayer player
                ? Wish.from(player, false, false)
                : java.util.Set.of();
    }

    /** PlayerMoves already checked the down against the buffer. Reserve the opening. */
    static boolean redirect(ServerPlayer player, Run expected, String node) {
        Active active = ACTIVE.get(player.getUUID());
        if (active == null
                || active.course.run() != expected
                || expected.node().equals(node)
                || active.course.end() != null
                || !expected.plan().graph().nodes().containsKey(node)) return false;
        active.course.enter(active, expected.linked(node, expected.ask().held(), now(player)));
        Sync.changed(
                active.fighter,
                active.course.run(),
                new Footing(now(player), active.stand, Travel.stand(player), player.onGround()),
                false);
        return true;
    }

    static boolean queue(LivingEntity body, Graph.Input input, Steering held) {
        Active active = ACTIVE.get(body.getUUID());
        return active != null
                && active.course.press(
                        input,
                        held,
                        Math.max(now(body), Rules.open(active.course.run())),
                        directions(body));
    }

    /** Forgets a press that counted, so that the node ends without following a link. */
    public static void unpress(LivingEntity body) {
        Active active = ACTIVE.get(body.getUUID());
        if (active != null) {
            active.course.unpress();
        }
    }

    /** Returns when a roll asked for now begins, or empty if the move doesn't allow it. */
    public static OptionalDouble roll(LivingEntity body) {
        Active active = ACTIVE.get(body.getUUID());
        return active == null ? OptionalDouble.of(now(body)) : active.course.roll(now(body));
    }

    /**
     * Between ticks the cut has already swept up to the paid roll. Release it before the next step.
     */
    public static void finishRoll(ServerPlayer player) {
        Active active = ACTIVE.get(player.getUUID());
        if (active != null && completed == now(player) && active.course.rollDue(completed)) {
            stop(player, End.ROLLED);
        }
    }

    public static void stop(LivingEntity body) {
        stop(body, End.STOPPED);
    }

    static void stop(LivingEntity body, End reason) {
        Late.drop(body);
        Active active = ACTIVE.get(body.getUUID());
        if (active != null) {
            active.course.stop(reason);
            finish(active);
        }
    }

    private static long now(LivingEntity body) {
        return body.level().getServer().getTickCount();
    }

    private static void tick(long now) {
        GuardReply.flush();
        Late.tick(now);
        List<Active> trials = null;
        // A hit may start or stop another's move.
        for (Active active : List.copyOf(ACTIVE.values())) {
            LivingEntity body = active.fighter.body();
            if (ACTIVE.get(body.getUUID()) != active) {
                continue;
            }
            Run before = active.course.run();
            if (!active.able(before)) {
                active.course.stop(End.STOPPED);
                finish(active);
                continue;
            }
            if (Rules.trial(before)) {
                if (trials == null) trials = new ArrayList<>();
                trials.add(active);
                continue;
            }
            if (Travel.split(body)) {
                tick(active, before, now(body));
                continue;
            }
            Stand standing = Travel.standing(body, active.stand);
            active.course.look(standing, new WorldRoom(body), now(body));
            // Only a player's step minds who is in its way.
            active.course.pass(run ->
                    body instanceof Player
                            ? Pass.find(run, standing, body, Crowd.of(body), new WorldRoom(body))
                            : Run.Passed.NONE);
            Footing footing = Travel.move(body, active.course.run(), active.stand, now(body));
            active.stand = footing.to();
            after(active, before, footing);
        }
        if (trials != null || Late.waiting())
            after(trials == null ? new ArrayList<>() : trials, now);
        GuardReply.flush();
        completed = now;
    }

    private static void tick(Active active, Run before, long tick) {
        LivingEntity body = active.fighter.body();
        Course course = active.course;
        Stand start =
                Travel.leapt(body, active.stand)
                        ? Travel.standing(body, active.stand)
                        : active.stand;
        Footing initial = new Footing(tick, start, start, body.onGround());
        course.tick(initial, new WorldField(active.fighter), active, motion(active, tick));
        publish(active, before, tick, start);
    }

    private static Course.Motion motion(Active active, long tick) {
        LivingEntity body = active.fighter.body();
        Course course = active.course;
        return (current, stand, from, to) -> {
            Stand here = Travel.standing(body, stand);
            course.look(here, new WorldRoom(body), tick);
            course.pass(run ->
                    body instanceof Player
                            ? Pass.find(run, here, body, Crowd.of(body), new WorldRoom(body))
                            : Run.Passed.NONE);
            Footing path = Travel.move(body, course.run(), stand, tick, from, to);
            active.stand = path.to();
            return path;
        };
    }

    private record Step(Active active, Run before, Stand start, Course.Slice slice) {
        boolean current() {
            return ACTIVE.get(active.fighter.body().getUUID()) == active;
        }

        void advance(boolean planning, double until) {
            slice.planning = planning;
            slice.until = until;
            active.course.tick(
                    slice.path,
                    new WorldField(active.fighter),
                    active,
                    motion(active, slice.path.tick()),
                    slice);
        }
    }

    @Nullable private static List<Active> joining;

    /** Every trial reaches the same boundary before any of them chooses a successor. */
    private static void after(List<Active> actors, long now) {
        var order = new Late.Order();
        Late.collect(now, order);
        List<Step> steps = new ArrayList<>();
        joining = actors;
        try {
            while (!actors.isEmpty() || !steps.isEmpty()) {
                if (!actors.isEmpty()) {
                    for (Active active : actors) {
                        LivingEntity body = active.fighter.body();
                        Stand start =
                                Travel.leapt(body, active.stand)
                                        ? Travel.standing(body, active.stand)
                                        : active.stand;
                        var initial = new Footing(now, start, start, body.onGround());
                        Run run = active.course.run();
                        steps.add(
                                new Step(
                                        active, run, start, new Course.Slice(order, initial, run)));
                    }
                    actors.clear();
                    steps.sort(Comparator.comparingInt(step -> step.active.fighter.body().getId()));
                }
                double until = now;
                for (Step step : steps) {
                    if (!step.current()) continue;
                    step.advance(true, now);
                    until = Math.min(until, step.slice.until);
                }
                steps.removeIf(step -> {
                    if (!step.current()) return true;
                    if (step.active.course.end() == null && step.slice.at < now) return false;
                    publish(step.active, step.before, now, step.start);
                    return true;
                });
                if (!actors.isEmpty()) continue;
                for (Step step : steps) {
                    if (step.current() && step.slice.at < until) step.advance(false, until);
                }
                order.before(until);
            }
        } finally {
            joining = null;
        }
        order.before(now);
        Late.resolved();
    }

    private static void publish(Active active, Run before, long tick, Stand start) {
        LivingEntity body = active.fighter.body();
        Course course = active.course;
        if (ACTIVE.get(body.getUUID()) != active) return;
        Run after = course.run();
        Footing footing = new Footing(tick, start, active.stand, body.onGround());
        if (course.end() != null) {
            Travel.moved(body, after, footing);
            finish(active);
        } else if (after.start() != before.start()
                || after.timing() != before.timing()
                || after.lock() != before.lock()
                || after.far() != before.far()
                || after.passed() != before.passed()
                || after.held() != before.held()) {
            Sync.changed(active.fighter, after, footing, false);
        } else {
            Travel.moved(body, after, footing);
        }
    }

    /** A tick of a body that has moved: whom the blades met, and what comes next. */
    private static void after(Active active, Run before, Footing footing) {
        // A creature may start another attack from its completion callback.
        if (Rules.trial(before) && joining != null) {
            joining.add(active);
            return;
        }
        active.course.tick(footing, new WorldField(active.fighter), active);
        Run after = active.course.run();
        if (active.course.end() != null) {
            finish(active);
        } else if (after.start() != before.start()
                || after.timing() != before.timing()
                || after.lock() != before.lock()
                || after.far() != before.far()
                || after.passed() != before.passed()
                || after.held() != before.held()) {
            Sync.changed(active.fighter, after, footing, false);
        }
    }

    private static void finish(Active active) {
        // Whoever is told may start the next move at once. A stop in the middle of a hit gets here
        // twice.
        LivingEntity body = active.fighter.body();
        if (!ACTIVE.remove(body.getUUID(), active)) {
            return;
        }
        Run run = active.course.run();
        End end = active.course.end();
        if (Live.on())
            Sync.source(body, run)
                    .node(
                            Kind.END,
                            run,
                            "",
                            Live.name(end),
                            end == End.DONE ? run.end() : now(body));
        if (end != End.DONE) {
            Late.drop(body);
        }
        if (body instanceof Player) {
            Sync.over(active.fighter, run, end);
            active.fighter.over(run, end);
            return;
        }
        // The next move turns on from where this one's blows went.
        body.setYRot((float) Mth.wrapDegrees(active.stand.yaw()));
        body.setYBodyRot(body.getYRot());
        Active outer = ending;
        ending = end == End.DONE ? active : null;
        try {
            active.fighter.over(run, end);
        } finally {
            ending = outer;
        }
        if (!ACTIVE.containsKey(body.getUUID())) {
            Sync.over(active.fighter, run, end);
        }
    }
}
