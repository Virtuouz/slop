package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Steps;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Profile.Response;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.engine.Evade;
import io.github.virtuouz.slop.combat.impl.move.engine.Presses;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply;
import io.github.virtuouz.slop.combat.impl.move.net.EndMessage;
import io.github.virtuouz.slop.combat.impl.move.net.MoveHeader;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage;
import io.github.virtuouz.slop.core.api.combat.Rolling;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A player's own moves in their own game, ahead of the server's word by as long as that takes. It
 * goes by the same rules. What the server says is compared with what was here at the same tick of
 * the move, not with now, and a difference is walked off within a few ticks instead of jumping.
 *
 * <p>Times are this game's ticks. Each one is: {@link #travel} in the middle of the body's own
 * tick, and {@link #tick} at its end.
 */
public final class Prediction {
    /** Walked off of a difference in a tick: this part, but never more than so many blocks. */
    private static final double PART = 0.3;

    private static final double LEAST = 0.04;
    static final double MOST = 0.15;

    /** A difference further than this is no slip but a jump, and the game itself deals with it. */
    private static final double ASTRAY = 4;

    /** So long the server may take to answer. Then a move that began here never did there. */
    private static final int UNANSWERED = 40;

    private static final int KEPT = 60;

    /** A node that ran here. */
    private static final class Known {
        int action;
        final String node;
        double start;
        // The number of the message that led to it.
        final int input;
        boolean confirmed;
        boolean finished;
        double far;

        Known(Run run, int input) {
            action = run.action();
            node = run.node();
            start = run.start();
            far = run.far();
            this.input = input;
        }
    }

    /**
     * The end of a tick.
     *
     * @param walked how far the player's own feet have taken them in all, without steps
     * @param mended how much of all differences was walked off in all
     */
    private record Was(long tick, Vec3 feet, Vec3 walked, Vec3 mended) {}

    private final Player body;
    private final Rules.Movement movement;
    private final Crowd crowd;
    private final Function<ResourceLocation, Optional<Plan>> plans;

    private long now;
    @Nullable private Run run;
    @Nullable private Known current;
    private Stand stand;
    // The last run, as long as a link may still go on from it.
    @Nullable private Run over;
    private int action;
    private final Deque<Known> known = new ArrayDeque<>();
    private final Deque<Was> past = new ArrayDeque<>();

    // A press that counted and waits for the node's end.
    @Nullable private Graph.Input pressed;
    private int pressedInput;
    private double pressedAt;
    private double down = Double.NaN;
    private double phase;
    private double release = Double.POSITIVE_INFINITY;
    private int releaseInput;
    private int chargeAction = -1;

    private int canceledInput;

    public void cancelCharge(int input) {
        canceledInput = input;
        stop();
    }

    public boolean beforeCancel(SnapshotMessage state) {
        return state.active().isPresent() && state.header().graphAck() < canceledInput;
    }

    public void phase(double fraction) {
        phase = fraction;
    }

    public void release(int input, double fraction) {
        if (run != null && run.charge() != null || pressed == Graph.Input.HEAVY) {
            release = now + fraction;
            releaseInput = input;
        }
    }

    public boolean showCharge() {
        return run != null && run.action() == chargeAction;
    }

    private Rules.Order captured;
    private double pressedDown;
    private double buffer;

    /** A new down replaces the waiting tap even if it becomes a hold. */
    public void down() {
        release = Double.POSITIVE_INFINITY;
        down = now + 1;
        if (run != null && down < Rules.open(run)) pressed = null;
    }

    private double freeAt;
    private Steering held = Steering.NONE;
    private Supplier<Optional<Ask>> anew = Optional::empty;
    // An ability's press that waits, as what its move would be, and whether it hands back.
    @Nullable private Supplier<Optional<Ask>> ability;
    private boolean abilityWoven;
    private int abilityInput;
    private double abilityFree;
    // The running move is an ability's, and the node that it hands back to.
    private boolean borrowed;
    private Rules.Facts facts;
    private Rules.Facts savedFacts;
    private double borrowedAt;
    private double abilityAt;
    private boolean autoTried;
    @Nullable private Run left;
    private double rollAt = Double.POSITIVE_INFINITY;
    // What a roll called off, until the server has answered.
    @Nullable private Run called;
    @Nullable private Known calledAs;

    @Nullable private Stride stride;
    private long carriedAt = Long.MIN_VALUE / 2;
    private boolean looked;
    private boolean passLooked;
    private double faced;
    private double pushed = Double.NaN;
    // How far this tick's step went, which isn't the player's own walking.
    private Vec3 stepped = Vec3.ZERO;
    private Vec3 walked = Vec3.ZERO;
    private Vec3 mended = Vec3.ZERO;
    private Vec3 fix = Vec3.ZERO;
    // How many ticks a message takes to the server and the answer back.
    private double delay;
    private double speed;

    public Prediction(
            Player body, Crowd crowd, Function<ResourceLocation, Optional<Plan>> plans, long now) {
        this.body = body;
        movement = new Rules.Movement(body);
        this.crowd = crowd;
        this.plans = plans;
        this.now = now;
        stand = Travel.stand(body);
        past.add(new Was(now, body.position(), walked, mended));
    }

    /** What runs, or null. */
    @Nullable
    public Run run() {
        return run;
    }

    public Set<Profile.Condition> visual(Steering keys, double plungeHeight) {
        return movement.visual(body, keys, plungeHeight);
    }

    /** The blade waits for the server even though the feet and input windows run ahead. */
    public boolean waiting() {
        return current != null && !current.confirmed && !showCharge();
    }

    public void steer(Steering keys) {
        movement.steer(keys);
        HammerStep.steer(body, keys);
    }

    public Stand stand() {
        return stand;
    }

    /** How far the body still is from where the server has it. */
    public Vec3 difference() {
        return fix;
    }

    /**
     * The player pressed something that the server was asked for just now.
     *
     * @param input the message's number
     * @param free from when on a move may begin, such as after a roll
     * @param ask what a move that begins anew would be. Only asked if one does
     */
    public void press(
            Graph.Input kind, Steering keys, int input, double free, Supplier<Optional<Ask>> ask) {
        called = null;
        if (ability != null) {
            // An ability waits for its turn, and the attack key does nothing until then.
            return;
        }
        movement.steer(keys);
        HammerStep.steer(body, keys);
        double at = Double.isNaN(down) ? now : down;
        down = Double.NaN;
        boolean waits = run == null && now < free - 1.0E-6;
        if (run != null || waits) {
            double window = waits ? 0 : Presses.buffer(body, run);
            if (pressed == null && (waits || at >= Rules.open(run) - window - 1.0E-6)) {
                pressedDown = at;
                captured = Rules.Order.attack(kind, keys, at, now);
                if (run != null) captured = captured.capture(body, movement, run);
                buffer = window;
                pressed = kind;
                pressedInput = input;
                pressedAt = now;
                held = keys;
                anew = ask;
                freeAt = free;
            }
            return;
        }
        if (over != null && Rules.trial(over) && now > Rules.expires(over)) over = null;
        if (over != null && Rules.trial(over)) {
            var order = Rules.Order.attack(kind, keys, now, now);
            Rules.link(body, over, order, now, facts).ifPresent(next -> begin(next, input));
            return;
        }
        Run next = over == null ? null : Rules.link(over, kind, keys, now).orElse(null);
        if (next != null) {
            begin(next, input);
        } else {
            anew(ask, input, kind);
        }
    }

    /**
     * The player pressed the key of an ability that has a move, and the server was asked for it
     * just now. It counts at any time in a node and begins as the node ends.
     *
     * @param woven whether the combo goes on after it with the node that would have come next
     * @param alone whether it only begins between combos
     * @param input the message's number
     * @param free from when on a move may begin, such as after a roll
     * @param ask what its move would be. Only asked as it begins
     */
    public void ability(
            boolean woven, boolean alone, int input, double free, Supplier<Optional<Ask>> ask) {
        called = null;
        if (ability != null || alone && (run != null || over != null)) {
            return;
        }
        // A press of the attack key that waited gives way.
        if (run == null || !Rules.trial(run)) pressed = null;
        abilityAt = now;
        ability = ask;
        abilityWoven = woven;
        abilityInput = input;
        abilityFree = free;
        if (run == null && now >= free - 1.0E-6) {
            weave(now, over);
        }
    }

    /**
     * Begins the ability that waits.
     *
     * @param at when
     * @param from the node that it hands back to if it is woven, or null
     * @return false if it has no way in
     */
    private boolean weave(double at, @Nullable Run from) {
        Supplier<Optional<Ask>> ask = ability;
        boolean woven = abilityWoven;
        int input = abilityInput;
        ability = null;
        if (from != null && Rules.trial(from)) {
            return profileAbility(ask, from, at);
        }
        Stand here = stand;
        Run next =
                ask.get()
                        .flatMap(wish ->
                                plans.apply(wish.move())
                                        .flatMap(plan ->
                                                Rules.beginAbility(
                                                        body,
                                                        action + 1,
                                                        plan,
                                                        wish,
                                                        at,
                                                        start ->
                                                                Leap.room(
                                                                        start,
                                                                        here,
                                                                        new WorldRoom(
                                                                                body, crowd)))))
                        .filter(Run::entersInTime)
                        .orElse(null);
        if (next == null) {
            return false;
        }
        begin(next, input);
        borrowed = true;
        left = woven ? from : null;
        return true;
    }

    private void anew(Supplier<Optional<Ask>> ask, int input, Graph.Input kind) {
        // Not where the mouse has turned since the last tick: the server doesn't know that yet.
        Stand here = stand;
        ask.get()
                .flatMap(wish ->
                        plans.apply(wish.move())
                                .flatMap(plan ->
                                        Rules.begin(
                                                body,
                                                movement,
                                                kind,
                                                action + 1,
                                                plan,
                                                wish,
                                                now,
                                                start ->
                                                        Leap.room(
                                                                start,
                                                                here,
                                                                new WorldRoom(body, crowd)))))
                .ifPresent(next ->
                        begin(
                                next.charge() == null
                                        ? next
                                        : Rules.resume(next, next.action(), phase),
                                input));
    }

    private void begin(Run next, int input) {
        begin(next, input, true);
    }

    private void begin(Run next, int input, boolean forecast) {
        called = null;
        run = forecast ? Travel.forecast(next, body) : next;
        if (run.charge() != null) chargeAction = run.action();
        speed =
                Travel.speed(
                        next,
                        body.isSprinting(),
                        body.position().subtract(body.xo, body.yo, body.zo));
        if (Rules.trial(next)) movement.enter(body, next);
        if (Rules.trial(next)) Sync.trace(body, next, input, false, "", next.start());
        facts = Rules.trial(next) ? new Rules.Facts(movement) : null;
        autoTried = false;
        over = null;
        action = next.action();
        looked = false;
        passLooked = next.passed() != null;
        pressed = null;
        rollAt = Double.POSITIVE_INFINITY;
        current = new Known(next, input);
        known.add(current);
        if (known.size() > 16) {
            known.removeFirst();
        }
    }

    /** A roll begins, or will as soon as the move lets it. Returns when, or empty if it can't. */
    public OptionalDouble roll() {
        if (run == null) {
            over = null;
            return OptionalDouble.of(now);
        }
        OptionalDouble at = Rules.roll(run, now);
        at.ifPresent(time -> rollAt = Math.min(rollAt, time));
        if (rollAt <= now) {
            Run off = run;
            Known as = current;
            end(End.ROLLED);
            called = off;
            calledAs = as;
        }
        return at;
    }

    public boolean airReady(Evade evade) {
        return movement.ready(evade.bundle().root().profile().rules().orElseThrow());
    }

    public void dodge(Evade evade, int ticks, int rollNumber) {
        if (run != null) return;
        var previous = called;
        stand = Travel.stand(body);
        begin(evade.run(body, evade.selected(), action + 1, now, ticks), 0);
        Sync.trace(body, run, rollNumber, false, "roll", now);
        called = previous;
    }

    /** Only after the owner's grant. The normal snapshot reconciles route and start. */
    public void exit(Evade evade, int ticks) {
        if (run != null && run.dodge() == null && !run.response(Response.ROLL)) return;
        stand = Travel.stand(body);
        begin(evade.run(body, evade.perfect(body, movement, crowd), action + 1, now, ticks), 0);
    }

    /** The server refused the roll, so there the move still runs. */
    public void rollRefused() {
        if (run != null && run.dodge() != null) {
            movement.refused(run.action());
            action = run.action() - 1;
            end(End.REFUSED);
        }
        if (run == null && called != null && now < called.end()) {
            run = called;
            if (Rules.trial(run)) {
                over = null;
                facts = new Rules.Facts(movement);
            }
            current = calledAs;
        }
        called = null;
    }

    /** A guard also cancels the saved roll fallback and any outstanding movement. */
    public void guard() {
        movement.guard(body);
        stop();
        called = null;
        calledAs = null;
        stride = null;
        fix = Vec3.ZERO;
    }

    /** Another weapon, death and the like: nothing goes on, and nothing links to it. */
    public void stop() {
        end(End.STOPPED);
    }

    private void end(End why) {
        chargeAction = -1;
        release = Double.POSITIVE_INFINITY;
        if (why != End.DONE) down = Double.NaN;
        boolean keep = why == End.ROLLED && run != null && Rules.trial(run) && !borrowed;
        if (keep) facts.record(Profile.Condition.ROLL);
        if (why == End.DONE && current != null && !Rules.trial(run)) current.finished = true;
        over = why == End.DONE || keep ? run : null;
        run = null;
        current = null;
        pressed = null;
        ability = null;
        borrowed = false;
        left = null;
        rollAt = Double.POSITIVE_INFINITY;
    }

    /** The server moved the body some other way, such as by a knockback: that counts. */
    public void pushed() {
        if (run != null && (body.onGround() || body.hurtTime == 0)) {
            pushed = run.start();
        }
        fix = Vec3.ZERO;
    }

    private Tumble tumble;
    private final Stride.Hang hang = new Stride.Hang();

    /** Whether the step has the body in the tick to come, and not the keys. */
    public boolean carries() {
        if (tumble != null) return true;
        return run != null
                && run.start() != pushed
                && Steps.may(body)
                && (Stride.carries(run, now + 1) || hang.holds(run, now + 1));
    }

    /**
     * Instead of the body's own movement in a tick.
     *
     * @return false if the step doesn't have it now, and it moves as always
     */
    public boolean travel() {
        if (tumble != null) {
            if (!tumble.advance(body)) tumble = null;
            return true;
        }
        stepped = Vec3.ZERO;
        Run move = run == null ? over : run;
        if (move != null && Rules.trial(move) && move.dodge() == null && Rolling.is(body)) {
            fix = Vec3.ZERO;
            return false;
        }
        mend(trimLimit() > 0);
        if (run == null) {
            return false;
        }
        long tick = now + 1;
        look(tick);
        HammerStep.enter(body, run);
        if (!carries()) {
            return false;
        }
        // Vanilla applies the jump before travel, even in the middle of a step.
        if (stride == null
                || carriedAt != tick - 1
                || Rules.trial(run) && body.onGround() && body.getDeltaMovement().y > 0) {
            stride = new Stride(body, crowd, body.getDeltaMovement().y);
        }
        Vec3 from = body.position();
        Stand before = new Stand(from, stand.yaw(), stand.pitch());
        double start = Travel.since(run, tick);
        boolean hanging = hang.holds(run, tick);
        boolean first = !hanging;
        if (run.lifts()) {
            // A landing and the next takeoff can fall inside one prediction tick.
            for (Graph.Height key : run.part().stride().lift()) {
                double at = run.time(key.tick());
                if (at >= tick) break;
                if (at <= start) continue;
                stride.go(
                        run,
                        before,
                        tick,
                        Travel.gone(run, start, at, before.yaw(), speed),
                        false,
                        first,
                        start,
                        at);
                first = false;
                start = at;
            }
        }
        stride.go(
                run,
                before,
                tick,
                Travel.gone(run, start, tick, before.yaw(), speed),
                !hanging && Stride.leaps(run, tick),
                first,
                start,
                tick);
        carriedAt = tick;
        stepped = body.position().subtract(from);
        // It ends without sliding on. The keys take over from a stand.
        body.setDeltaMovement(0, stride.fall(), 0);
        return true;
    }

    private void look(long tick) {
        if (!passLooked && run.part().pass().isPresent()) {
            passLooked = true;
            Stand from = new Stand(body.position(), stand.yaw(), stand.pitch());
            run = run.passing(Pass.find(run, from, body, crowd, new WorldRoom(body, crowd)));
        }
        Graph.Flight flight = run.part().flight().orElse(null);
        if (!looked && flight != null && run.time(flight.launch()) < tick) {
            looked = true;
            Stand from = new Stand(body.position(), stand.yaw(), stand.pitch());
            double at = Math.max(tick - 1, run.start());
            run = run.reaching(Leap.reach(run, from, new WorldRoom(body, crowd), at));
        }
    }

    private double trimLimit() {
        if (run == null || !Rules.trial(run)) return 0;
        var rules = run.plan().profile().rules().orElseThrow();
        return rules.nodes().get(run.node()).motion().trim();
    }

    private void mend(boolean trim) {
        double length = fix.length();
        if (length < 1.0E-3) {
            fix = Vec3.ZERO;
            return;
        }
        // A trim step can exceed the whole slip allowance before the next packet.
        // Follow its accepted feet now, before sending our position back.
        double part = trim ? length : Math.min(length, Math.clamp(length * PART, LEAST, MOST));
        Vec3 wanted = fix.scale(part / length);
        Vec3 allowed =
                Entity.collideBoundingBox(
                        body,
                        wanted,
                        body.getBoundingBox().deflate(1.0E-5),
                        body.level(),
                        java.util.List.of());
        body.setPos(body.position().add(allowed));
        mended = mended.add(allowed);
        // What a wall keeps from it is given up.
        fix = fix.subtract(wanted);
    }

    /** A tick is over. */
    public void tick(long tick) {
        // The final turn still belongs to this tick even if goOn ends the move.
        faced = 0;
        movement.observe(body);
        Was before = past.getLast();
        boolean had = run != null;
        now = tick;
        Vec3 feet = body.position();
        Vec3 fixed = mended.subtract(before.mended);
        walked = walked.add(feet.subtract(before.feet).subtract(fixed).subtract(stepped));
        stepped = Vec3.ZERO;
        past.add(new Was(now, feet, walked, mended));
        if (past.size() > KEPT) {
            past.removeFirst();
        }
        if (had) {
            Footing footing = new Footing(tick, stand, turned(tick), body.onGround());
            stand = footing.to();
            if (facts != null && body.horizontalCollision) facts.record(Profile.Condition.WALL);
            var air = run.airPhase();
            if (air != null && air.waiting(run)) {
                Run next =
                        air.advance(
                                run, Math.max(run.start(), tick - 1), tick, Travel.supported(body));
                if (next == null) {
                    end(End.FELL);
                    return;
                }
                run = next;
            }
            goOn(footing);
        } else {
            stand = Travel.stand(body);
            if (ability != null) {
                if (now >= abilityFree - 1.0E-6) {
                    weave(now, over);
                }
            } else if (pressed != null && now >= freeAt - 1.0E-6) {
                Graph.Input kind = pressed;
                pressed = null;
                press(kind, held, pressedInput, freeAt, anew);
            }
        }
        if (over != null && now > Rules.expires(over)) {
            over = null;
        }
        if (current != null && !current.confirmed && now - current.start > UNANSWERED) {
            end(End.REFUSED);
        }
    }

    private Stand turned(long tick) {
        boolean faces = Travel.faces(run, tick);
        Stand to =
                Travel.turned(
                        run,
                        stand,
                        Travel.stand(body),
                        tick,
                        faces ? Travel.mark(run, body, crowd) : null);
        faced = faces && !StrikeFacing.active(run) ? Mth.wrapDegrees(to.yaw() - stand.yaw()) : 0;
        return to;
    }

    /**
     * By how many degrees the move turned to whom it passed in the last tick. The look may go with
     * it, see {@code LookTurn}; nothing here asks whether it does.
     */
    public double faced() {
        return faced;
    }

    /** Whether the tick to come turns the move to whom it passed. */
    public boolean faces() {
        return run != null && !StrikeFacing.active(run) && Travel.faces(run, now + 1);
    }

    private void goOn(Footing footing) {
        while (run != null) {
            if (rollAt <= now) {
                end(End.ROLLED);
            } else if (run.part().flight().isPresent()) {
                switch (Rules.landing(run, footing)) {
                    case LANDED -> {
                        String to = run.part().flight().get().to();
                        int input = current.input;
                        begin(run.landed(to, now), input);
                    }
                    case MISSED -> end(End.FELL);
                    case FLYING -> {}
                }
                return;
            } else if (run.charge() != null) {
                double at = Math.min(run.end(), Math.max(run.start(), release));
                if (at > now) return;
                boolean up = release <= at;
                begin(run.charge().advance(run, at, up), up ? releaseInput : current.input);
            } else if (Rules.trial(run) && !borrowed && profileFollow()) {
                continue;
            } else if (run.end() <= now) {
                follow();
            } else {
                return;
            }
        }
    }

    private boolean profileAbility(Supplier<Optional<Ask>> ask, Run from, double at) {
        Ask wish = ask.get().orElse(null);
        if (wish == null) return false;
        var order =
                new Rules.Order(
                        Profile.Request.ABILITY, wish.held(), abilityAt, abilityAt, wish.move());
        double due = order.due(from);
        if (!Double.isFinite(due)) {
            ability = null;
            return false;
        }
        if (due > at) return false;
        ability = null;
        Run next = Rules.link(body, from, order, run == null ? at : due, facts).orElse(null);
        if (next == null) return false;
        savedFacts = facts;
        begin(next, abilityInput);
        borrowed = true;
        borrowedAt = next.start();
        left = abilityWoven ? from : null;
        return true;
    }

    private boolean profileFollow() {
        if (ability != null && profileAbility(ability, run, now)) return true;
        if (pressed != null) {
            var order = captured.buffered(run, buffer);
            double due = order.due(run);
            if (due <= now) {
                pressed = null;
                Run next = Rules.link(body, run, order, due, facts).orElse(null);
                if (next != null) {
                    begin(next, pressedInput);
                    ability = null;
                    return true;
                }
            }
        }
        if (!autoTried) {
            var order = Rules.Order.automatic(run);
            double due = facts.automatic(body, run, now);
            if (due <= now) {
                autoTried = true;
                Run next = Rules.link(body, run, order, due, facts).orElse(null);
                if (next != null) {
                    begin(next, current.input);
                    ability = null;
                    return true;
                }
            }
        }
        return false;
    }

    private void follow() {
        if (Rules.trial(run)) {
            if (!borrowed && profileFollow()) return;
            Run back =
                    !borrowed
                            ? run
                            : left == null
                                    ? null
                                    : Rules.resume(left, run.action(), run.end() - borrowedAt);
            if (borrowed && back != null) facts = savedFacts;
            savedFacts = null;
            Graph.Input pending = pressed;
            double at = run.end();
            end(End.DONE);
            over = back;
            stand = Travel.stand(body);
            if (back != null && pending != null) {
                var order = Rules.Order.attack(pending, held, at, at);
                Rules.link(body, back, order, at, facts)
                        .ifPresent(next -> begin(next, pressedInput));
            }
            return;
        }
        // After an ability a press goes on from the node that it came out of.
        boolean was = borrowed;
        Run back = !was ? run : left == null ? null : Rules.handedBack(left, run);
        if (ability != null) {
            Supplier<Optional<Ask>> waits = ability;
            double at = run.end();
            end(End.DONE);
            stand = Travel.stand(body);
            ability = waits;
            if (!weave(at, back)) {
                over = back;
            }
            return;
        }
        Graph.Input kind = pressed;
        Steering keys = held;
        Run next =
                was || kind == null
                        ? null
                        : Rules.link(run, kind, keys, Math.max(pressedAt, Rules.open(run)))
                                .orElse(null);
        int input = pressedInput;
        if (next != null) {
            begin(next, input);
            return;
        }
        Supplier<Optional<Ask>> ask = anew;
        end(End.DONE);
        over = back;
        // Free again, it faces where the body looks.
        stand = Travel.stand(body);
        if (kind == null) {
            return;
        }
        next = was && back != null ? Rules.link(back, kind, keys, back.end()).orElse(null) : null;
        if (next != null) {
            begin(next, input);
        } else {
            anew(ask, input, kind);
        }
    }

    // One decision per receipt, including out-of-order decisions above a gap.
    private static final int HISTORY = 64;
    private MoveHeader confirmed;
    private SnapshotMessage lastState;
    private final LinkedHashMap<Long, CommandReply> replies = new LinkedHashMap<>();
    private boolean missing;

    private boolean accept(MoveHeader header) {
        if (!header.visit().actor().uuid().equals(body.getUUID())) return false;
        if (confirmed != null) {
            if (RunClock.older(header, confirmed)) return false;
            if (!header.visit().actor().equals(confirmed.visit().actor())
                    || header.visit().generation() != confirmed.visit().generation()
                    || header.equipment() != confirmed.equipment()
                    || !header.revision().equals(confirmed.revision())) {
                stop();
                called = null;
                known.clear();
                replies.clear();
                fix = Vec3.ZERO;
                action = (int) header.visit().action();
                lastState = null;
            }
        }
        confirmed = header;
        return true;
    }

    /** Terminal receipts can finish out of order. Only graph commands use our numbers. */
    public void told(CommandReply reply) {
        if (!accept(reply.header()) || replies.putIfAbsent(reply.sequence(), reply) != null) return;
        if (replies.size() > HISTORY) {
            if (replies.pollFirstEntry().getKey() > confirmed.acknowledged()) missing = true;
        }
        switch (reply.command()) {
            case PRESS, RELEASE, HOLD, ABILITY, STEER -> {
                if (reply.skip() > 0) {
                    refuse(reply.skip(), reply.number());
                }
                if (reply.result() != CommandReply.Result.ACCEPTED) {
                    refuse(reply.number(), (long) reply.number() + 1);
                }
            }
            default -> {}
        }
    }

    private void refuse(int first, long after) {
        if (pressed != null && first <= pressedInput && pressedInput < after) pressed = null;
        if (ability != null && first <= abilityInput && abilityInput < after) ability = null;
        if (calledAs != null && first <= calledAs.input && calledAs.input < after) called = null;
        if (current != null
                && !current.confirmed
                && first <= current.input
                && current.input < after) {
            told(new EndMessage(body.getId(), current.input, current.action, End.REFUSED));
        }
    }

    public boolean needsSnapshot() {
        boolean request = missing;
        missing = false;
        return request;
    }

    /** The full state is independent of the order of the v1 run and end announcements. */
    public void told(SnapshotMessage state) {
        if (beforeCancel(state)) return;
        if (lastState != null
                && lastState.header().visit().equals(state.header().visit())
                && (state.tick() < lastState.tick()
                        || state.equals(lastState)
                        || lastState.active().isEmpty() && state.active().isPresent())) return;
        if (!accept(state.header())) return;
        SnapshotMessage previous = lastState;
        lastState = state;
        if (state.active().isEmpty()) {
            if (state.guard() != SnapshotMessage.Guard.DOWN) {
                guard();
            } else if (state.reason().equals("done")) {
                if (run != null && run.action() == confirmed.visit().action()) follow();
            } else if (run != null && run.action() <= confirmed.visit().action()) {
                stop();
            }
            return;
        }
        var active = state.active().get();
        RunMessage message = active.run();
        // An older lap or an unacknowledged key-up must not restart the wind-up.
        if (showCharge()
                && current.action == message.action()
                && (current.input > state.header().graphAck()
                        || run.charge() != null
                                && run.node().equals(message.node())
                                && message.before() < run.before())) return;
        boolean repeat =
                previous != null
                        && previous.active().isPresent()
                        && previous.header().visit().equals(confirmed.visit());
        boolean changed =
                previous != null
                        && previous.active().isPresent()
                        && (!repeat
                                || !previous.active().get().entry().equals(active.entry())
                                || previous.active().get().start() != active.start());
        if (current != null
                && current.action > message.action()
                && current.input > message.answered()) return;
        if (!state.ground() && !confirmed.revision().equals("v1"))
            movement.restore(message.action(), active.aerials(), active.hung());
        if (current != null
                && (current.action == message.action()
                        || !current.confirmed && current.input <= message.answered())
                && current.node.equals(message.node())
                && (!changed || repeat || !current.confirmed)) {
            double start = current.start;
            if (repeat) start += active.start() - previous.active().get().start();
            // A late confirmation still describes our original step. Rewinding it both
            // repeats travel and shuts an input window that has already opened.
            // A takeoff snapshot can arrive before travel. Skipping a sample here loses its lift.
            if (!run.airStep() && run.airPhase() == null)
                start = Math.min(start, now - message.age());
            // A new server visit can confirm the return we already took. Keep
            // its collision history instead of replaying the full drawn step.
            boolean correction = changed && (repeat || current.confirmed || Rules.trial(run));
            agree(message, current, state, start, correction);
            return;
        }
        // A stall can outlast the whole step. Compare its recorded feet without
        // adopting the opener again. Trial nodes can revisit the same action.
        if (current == null && confirmed.revision().equals("v1")) {
            for (Known pastRun : known) {
                if (pastRun.finished
                        && pastRun.action == message.action()
                        && pastRun.node.equals(message.node())) {
                    agree(message, pastRun, state, pastRun.start, false);
                    return;
                }
            }
        }
        if (!changed
                && known.stream()
                        .anyMatch(k ->
                                k.action == message.action()
                                        && k.node.equals(message.node())
                                        && k.confirmed)) return;
        agree(state, active);
    }

    /** Walk can send a position correction without a new snapshot. */
    public void place(RunMessage message) {
        if (!sane(message) || message.locked() || lastState == null || lastState.active().isEmpty())
            return;
        RunMessage last = lastState.active().get().run();
        if (message.action() != last.action()
                || !message.node().equals(last.node())
                || message.age() < last.age()) return;
        if (current != null
                && current.action == last.action()
                && current.node.equals(last.node())
                && RunClock.branch(run, message))
            place(message.at(), current.start + message.age(), false);
    }

    /** The server says what this player does. */
    public void told(RunMessage message) {
        if (!sane(message)) return;
        boolean answers =
                current != null && !current.confirmed && message.answered() >= current.input;
        Known same = null;
        for (Known one : known) {
            if (one.action == message.action() && one.node.equals(message.node())) same = one;
        }
        if (same == null && answers && current.node.equals(message.node())) same = current;
        if (same != null) {
            agree(message, same, null, same.start, false);
        } else if (answers || message.action() >= action && !landsLater(message)) {
            adopt(message);
        }
    }

    /** The server has landed already, and this body, a little behind in its fall, still will. */
    private boolean landsLater(RunMessage message) {
        return run != null
                && message.action() == run.action()
                && run.part().flight().filter(f -> f.to().equals(message.node())).isPresent();
    }

    private void agree(
            RunMessage message,
            Known same,
            @Nullable SnapshotMessage state,
            double start,
            boolean changed) {
        boolean first = !same.confirmed;
        same.confirmed = true;
        if (first && message.age() <= 1) {
            double sample = Math.max(0, now - start - message.age());
            delay = delay == 0 ? sample : delay + (sample - delay) * 0.5;
        }
        Stand at = state == null ? message.at() : state.at();
        double then =
                start
                        + (state == null
                                ? message.age()
                                : state.tick() - state.active().orElseThrow().start());
        boolean positioned = state != null || !message.locked();
        if (same != current) {
            if (positioned && !first) place(at, then, false);
            return;
        }
        var active = state == null ? null : state.active().orElseThrow();
        boolean branch =
                changed
                        || !RunClock.branch(run, message)
                        || run.start() != start
                        || active != null
                                && (!active.timing().equals(run.timing())
                                        || active.offset() != run.part().from());
        boolean route = message.passed() != null && !message.passed().same(run.passed());
        boolean reach = run.far() != message.far() && (state != null || same.far != message.far());
        same.far = message.far();
        if (branch
                || route
                || reach
                || run.action() != message.action()
                || run.held() != message.held()
                || !Objects.equals(run.lock(), message.locked() ? message.at() : null)) {
            Run next =
                    (active == null
                                    ? message.run(plans, then)
                                    : RunClock.restore(active, plans, start))
                            .orElse(null);
            if (next == null) {
                stop();
                return;
            }
            if (!branch && next.passed() == null && run.passed() != null)
                next = next.passing(run.passed());
            if (!changed && run.hurt()) next = next.struck();
            action = same.action = message.action();
            same.start = start;
            if (Rules.trial(next) && (facts == null || changed)) facts = new Rules.Facts(movement);
            movement.rememberSide(next);
            // The server may see the same contact a tick later, after processing
            // movement packets. Neither snapshot may replay the landing on the owner.
            var air = run.airPhase();
            if (air != null
                    && next.airPhase() != null
                    && run.sameVisit(next)
                    && run.start() == next.start()
                    && !air.waiting(run)
                    && next.time(air.landing()) >= run.time(air.landing()))
                next = next.retimed(run.timing());
            run = next;
            passLooked = next.passed() != null;
            looked =
                    reach
                            || run.part()
                                    .flight()
                                    .filter(f -> run.time(f.launch()) < then)
                                    .isPresent();
            if (pressed != null
                    && (pressedDown < Rules.open(run) - buffer - 1.0E-6
                            || pressedAt > Rules.expires(run))) pressed = null;
        }
        if (positioned) {
            if (state != null || branch || route) {
                stand = state != null && then == now ? at : at.at(body.position());
                // The snapshot is behind our clock. Don't turn back by the line delay each tick.
                if (run.passes() && then < now && then >= past.getFirst().tick) {
                    for (Was one : past) {
                        if (one.tick > then && Travel.faces(run, one.tick)) {
                            stand =
                                    Travel.turned(
                                            run,
                                            stand,
                                            stand.at(one.feet),
                                            one.tick,
                                            Travel.mark(run, body, crowd));
                        }
                    }
                    stand = stand.at(body.position());
                }
            }
            boolean reroute = branch || route || reach;
            if (!first || reroute || state != null) {
                place(at, then, reroute);
                if (state != null && !reroute && !Rules.trial(run) && echo(at, then))
                    fix = Vec3.ZERO;
            }
        }
    }

    // Once the step releases, Walk can accept movement again. A snapshot can echo
    // the exact position we sent mid-correction. Don't walk back to it.
    private boolean echo(Stand at, double then) {
        if (fix.lengthSqr() < 1e-6 || Stride.carries(run, now + 1)) return false;
        // Larger differences matter through the server's last carried tick.
        if (fix.lengthSqr() > Walk.NEAR * Walk.NEAR && Stride.carries(run, (long) Math.ceil(then)))
            return false;
        for (Was one : past.reversed()) {
            if (one.tick < run.start()) break;
            if (one.feet.distanceToSqr(at.feet()) < 1e-8
                    && one.mended.subtract(mended).distanceToSqr(fix) < 1e-8) return true;
        }
        return false;
    }

    /** The server does something else than this game thought. */
    private void adopt(RunMessage message) {
        double then = now - Math.round(delay);
        Run told = message.run(plans, then).orElse(null);
        if (told == null) {
            end(End.STOPPED);
            return;
        }
        begin(told, message.answered());
        borrowed = false;
        left = null;
        current.confirmed = true;
        looked = message.age() > 0 && told.part().flight().isPresent();
        stand = new Stand(body.position(), message.at().yaw(), message.at().pitch());
        if (!message.locked()) {
            place(message, then, true);
        }
    }

    private void place(RunMessage message, double then, boolean anew) {
        place(message.at(), then, anew);
    }

    /** Restore first, then offer the one outstanding press allowed by today's policy once. */
    private void agree(SnapshotMessage state, SnapshotMessage.Active active) {
        RunMessage message = active.run();
        double then = now - Math.round(delay);
        Run told =
                RunClock.restore(active, plans, then - (state.tick() - active.start()))
                        .orElse(null);
        if (told == null) {
            stop();
            return;
        }
        Graph.Input waiting = pressed;
        boolean replay =
                waiting != null
                        && pressedInput > state.header().graphAck()
                        && pressedDown >= Rules.open(told) - buffer - 1.0E-6
                        && pressedAt <= told.end();
        if (ability != null && abilityInput <= state.header().graphAck()) ability = null;
        begin(told, message.answered(), false);
        if (replay) pressed = waiting;
        borrowed = false;
        left = null;
        current.confirmed = true;
        looked = told.part().flight().filter(f -> told.time(f.launch()) < then).isPresent();
        stand = then == now ? state.at() : state.at().at(body.position());
        place(state.at(), then, true);
    }

    /**
     * Finds how far the body is from where it should be.
     *
     * @param then when, on this game's clock, the body was where the message says
     * @param anew whether the step since then went wrong, and not only where it began
     */
    private void place(Stand at, double then, boolean anew) {
        // We have no matching history for a server sample ahead of this lift.
        // Comparing it to the previous tick would add the next stride twice.
        if (run != null && run.airStep() && then > now && !anew) return;
        Was was = null;
        for (Was one : past) {
            if (one.tick <= then + 1.0E-6) {
                was = one;
            }
        }
        if (was == null) {
            missing = true;
            return;
        }
        Vec3 off = at.feet().subtract(was.feet).subtract(mended.subtract(was.mended));
        if (anew) {
            Vec3 way = Travel.gone(run, Math.max(then, run.start()), now, at.yaw(), speed);
            Vec3 should = at.feet().add(way).add(walked.subtract(was.walked));
            off = should.subtract(body.position());
        }
        // Up and down is for the ground and for gravity.
        off = off.multiply(1, 0, 1);
        fix = off.length() > Math.max(ASTRAY, trimLimit()) ? Vec3.ZERO : off;
    }

    /** The server says that a move is over, or never began. */
    public void told(EndMessage message) {
        if (message.visit().isPresent()
                && confirmed != null
                && !confirmed.visit().equals(message.visit().get())) return;
        if (message.end() == End.REFUSED) {
            if (pressed != null && message.answered() == pressedInput) {
                pressed = null;
            }
            if (ability != null && message.answered() == abilityInput) {
                ability = null;
            }
            if (current != null && !current.confirmed && message.answered() == current.input) {
                // The count goes on from the last one there was.
                action = current.action - 1;
                known.remove(current);
                end(End.REFUSED);
            }
            return;
        }
        if (message.release().isPresent() && (run == null || message.action() == run.action())) {
            tumble = new Tumble(message.release().get(), body);
            fix = Vec3.ZERO;
            stride = null;
        }
        // Its end of its own accord comes here too, at its time.
        if (run != null && message.action() == run.action() && message.end() != End.DONE) {
            end(message.end());
        }
    }

    /** The server confirms a hit. Some links ask for one. */
    public void met(Contact contact, boolean hurt) {
        if (facts != null && run != null && contact.action() == run.action()) facts.contact();
        if (hurt && run != null && contact.action() == run.action()) {
            if (Rules.trial(run) && movement.hang(body, run))
                hang.start(run, (long) Math.ceil(run.start() + contact.time()));
            run = run.struck();
        }
    }

    /** Numbers that would put the body nowhere never get further than here. */
    public static boolean sane(RunMessage message) {
        Stand at = message.at();
        return Float.isFinite(message.age())
                && message.age() >= 0
                && Float.isFinite(message.before())
                && Double.isFinite(message.behind())
                && Double.isFinite(message.speed())
                && Float.isFinite(message.mainLength())
                && Float.isFinite(message.offLength())
                && message.far() >= 0
                && message.far() <= 1
                && Double.isFinite(at.feet().lengthSqr())
                && Double.isFinite(message.feet().lengthSqr())
                && Double.isFinite(at.yaw())
                && Double.isFinite(at.pitch());
    }
}
