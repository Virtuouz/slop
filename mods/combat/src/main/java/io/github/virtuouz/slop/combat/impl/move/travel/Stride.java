package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.Steps;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.weapon.spear.SpearStep;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * How a step carries a player, tick by tick. The server and the player's own game both reckon with
 * this, so that they come to the same place without asking each other. While it lasts the movement
 * keys add nothing.
 */
public final class Stride {
    // In water and lava, wading, a step is sluggish, as a roll is.
    private static final double IN_LIQUID = 0.6;

    /** What gravity leaves a body that stands: it always presses down a little. */
    static final double STANDING = -0.0784;

    /** To get out of somebody's way in the air, a leap bends by so much in a tick at most. */
    private static final double BEND = 0.35;

    private static final double EPSILON = 1.0E-4;

    private static final ResourceLocation SPRINTING =
            ResourceLocation.withDefaultNamespace("sprinting");

    /** A confirmed hit buys only the next few ticks of this visit. */
    static final class Hang {
        private int action;
        private double start;
        private long from;
        private long until;

        void start(Run run, long tick) {
            action = run.action();
            start = run.start();
            from = tick + 1;
            until = tick + Rules.motion(run).hang();
        }

        boolean holds(Run run, long tick) {
            return tick >= from && tick <= until && action == run.action() && start == run.start();
        }
    }

    private final Player body;
    private final Crowd crowd;
    // The speed downward, and how high the ground was that the body stood on last.
    private double fall;
    private double ground;
    private boolean cut;
    // What the node that began then keeps.
    private double keptFor = Double.NaN;
    private double distance;
    private final HammerApproach hammer = new HammerApproach();
    private final HammerLane lane = new HammerLane();
    private final ScytheStep scythe = new ScytheStep();
    private final SpearStep spear = new SpearStep();
    private double liftStart = Double.NaN;
    private int arc;
    private boolean open;
    private double floor;
    private double cap;
    private Tumble.Release release;
    private double releaseStart = Double.NaN;

    Tumble.Release release(Run run) {
        return run.start() == releaseStart ? release : null;
    }

    /**
     * @param fall the speed upward that the body has, below 0 if it falls
     */
    public Stride(Player body, Crowd crowd, double fall) {
        this.body = body;
        this.crowd = crowd;
        this.fall = fall;
        ground = body.getY();
    }

    /** Whether the run's step has the body in this tick. The keys are the player's otherwise. */
    public static boolean carries(Run run, long tick) {
        // The feet gather before the slam. A held key already chose that step.
        if (HammerStep.active(run) && tick > run.start() && tick <= run.start() + 13) return true;
        List<Graph.Place> step = run.step();
        if (lifting(run, Travel.since(run, tick), tick) || falling(run, Travel.since(run, tick)))
            return true;
        int first = 0;
        int last = step.size() - 1;
        while (first < last && step.get(first).at().equals(step.get(first + 1).at())) {
            first++;
        }
        if (last <= first) {
            return false;
        }
        if (leaps(run, tick)) {
            // Up there nothing but the leap moves it, until it lands.
            return true;
        }
        while (step.get(last).at().equals(step.get(last - 1).at())) {
            last--;
        }
        return (run.inheritsSpeed() ? run.start() : run.time(step.get(first).tick())) < tick
                && run.time(step.get(last).tick()) > Travel.since(run, tick);
    }

    static boolean lifting(Run run, double from, double to) {
        return run.inFlight(from, to) || run.arc(from, to) >= 0;
    }

    /** Keep simulating the fall even if the last part of the step has no forward travel. */
    static boolean falling(Run run, double from) {
        if (!run.lifts()) return false;
        var last = run.part().stride().lift().getLast();
        return last.blocks() > 0
                && from >= run.time(last.tick())
                && from < run.time(run.step().getLast().tick());
    }

    /** Whether the body is in the air by its own leap, or takes off in this tick. */
    static boolean leaps(Run run, long tick) {
        return run.part().flight().filter(flight -> run.time(flight.launch()) < tick).isPresent();
    }

    /** The speed upward with which the next tick goes on. */
    public double fall() {
        return fall;
    }

    /** Whether something has held the step up since it began. */
    public boolean cut() {
        return cut;
    }

    /** Moves the body for one tick. */
    public void go(Run run, Stand before, long tick) {
        go(
                run,
                before,
                tick,
                Travel.wanted(run, before, tick),
                leaps(run, tick),
                true,
                Travel.since(run, tick),
                tick);
    }

    /** Gravity belongs to the tick, even when more than one node carries it. */
    Vec3 go(
            Run run,
            Stand before,
            long tick,
            Vec3 wanted,
            boolean leaps,
            boolean first,
            double start,
            double end) {
        if (HammerStep.active(run)) wanted = HammerStep.move(body, run, before, start, end, wanted);
        if (run.dodge() == null && run.plan().id().toString().startsWith("slop_combat:spear/"))
            wanted = spear.move(run, body, crowd, before, wanted, start, end);
        int current = run.arc(start, end);
        boolean lifting = current >= 0;
        Vec3 move;
        var roll = run.dodge();
        boolean drawn = roll != null && (roll.drawn() || !roll.air().isEmpty());
        if (run.inFlight(start, end)) {
            var shot = run.ballistic();
            double at = end - run.time(shot.launch().tick());
            if (HammerApproach.active(run))
                wanted = hammer.move(run, body, crowd, wanted, start, end);
            move = stop(wanted, Steps.GAP);
            if (end >= run.time(shot.landing())) move = move.add(0, -1e-6, 0);
            fall = shot.velocity(at).y;
            leaps = true;
        } else if (roll != null
                && roll.flying(run.tick(tick) * roll.ticks() / run.part().ticks())) {
            move = stop(wanted, Steps.GAP);
            fall = STANDING;
            leaps = true;
        } else if (leaps) {
            move = stop(clearing(run, before, tick, wanted), Steps.GAP);
            fall = move.y;
        } else {
            double scale = slowness();
            if (body.isShiftKeyDown() && Rules.trial(run)) scale *= Rules.motion(run).sneakScale();
            wanted = wanted.multiply(scale, 1, scale);
            // A second horizontal move still needs a ground check.
            double down = first ? fall : body.onGround() ? -1.0E-6 : 0;
            move = new Vec3(wanted.x, wanted.y != 0 ? wanted.y : down, wanted.z);
            if (lifting) {
                var step = run.part().stride();
                var keys = step.lift();
                Graph.Height launch = keys.get(current);
                if (liftStart != run.start() || arc != current) {
                    liftStart = run.start();
                    arc = current;
                    open = launch.blocks() > 0 || endsInAir(keys, current);
                    floor = body.getY();
                    if (launch.blocks() > 0) {
                        // The drawing's starting height is already in the world.
                        floor -= step.height(run.tick(start));
                    } else if (current == 0) {
                        floor += supportGap(keys);
                        ground = floor;
                    }
                    cap = Double.POSITIVE_INFINITY;
                }
                // Hold the height across flat keys. Don't bank lift lost under a ceiling.
                double height = Math.min(cap, step.height(run.tick(end)));
                double up = floor + height - body.getY();
                if (height == 0) up -= 1e-6;
                move = new Vec3(move.x, up, move.z);
                fall = STANDING;
                if (open && end >= run.time(keys.getLast().tick()) && up < 0) {
                    // Keep the descent when the drawing lets go above the landing.
                    double since = Math.max(start, run.time(keys.get(keys.size() - 2).tick()));
                    fall =
                            falls(
                                    body,
                                    (height - Math.min(cap, step.height(run.tick(since))))
                                            / (end - since));
                }
            }
            // Past somebody it keeps no distance: the way was laid out around them.
            if (HammerApproach.active(run)) {
                move = hammer.move(run, body, crowd, move, start, end);
                wanted = new Vec3(move.x, wanted.y, move.z);
            } else if (ScytheStep.active(run)) {
                move = scythe.move(run, body, crowd, move, start, end);
                wanted = new Vec3(move.x, wanted.y, move.z);
            } else
                move =
                        run.passes()
                                ? move
                                : keep(run, move, lane.turning(body, run, before, start));
            if (!drawn && !(lifting && (open || run.part().stride().crossEdges()))) {
                Vec3 safe = Steps.stayUp(body, move, lowest());
                if (lifting && safe.subtract(move).horizontalDistance() > EPSILON) {
                    cap = Math.max(0, body.getY() - floor);
                    safe = new Vec3(safe.x, Math.min(0, safe.y), safe.z);
                }
                move = safe;
            }
            if (!run.passes() || !run.perfectDodge())
                move = stop(move, run.passes() ? Pass.NEAR : Steps.GAP);
        }
        if ((ScytheStep.active(run) || HammerApproach.active(run)) && lifting)
            body.resetFallDistance();
        Vec3 from = body.position();
        body.move(MoverType.SELF, move);
        Vec3 less = wanted.subtract(body.position().subtract(from));
        if (run.inFlight(start, end)) {
            var shot = run.ballistic();
            releaseStart = run.start();
            Vec3 v = shot.velocity(end - run.time(shot.launch().tick()));
            v = Travel.level(run.ask().mirrored() ? v.multiply(-1, 1, 1) : v, before.yaw());
            if (less.horizontalDistance() > EPSILON) v = v.multiply(0, 1, 0);
            if (body.verticalCollision) v = v.multiply(1, 0, 1);
            release =
                    body.onGround() ? null : new Tumble.Release(body.position(), v, shot.gravity());
        } else if ((lifting || leaps || falling(run, start)) && end > start) {
            // Keyed arcs have no launch velocity. Use the last accepted slice.
            releaseStart = run.start();
            Vec3 v = body.position().subtract(from).scale(1 / (end - start));
            release = body.onGround() ? null : new Tumble.Release(body.position(), v, .08);
        }
        cut |= less.horizontalDistance() > EPSILON;
        if (lifting && move.y > 0 && body.verticalCollision) {
            cap = Math.max(0, body.getY() - floor);
            cut = true;
        }
        if (!lifting && !leaps && first) {
            fall = falls(body, body.verticalCollision ? 0 : fall);
        }
        if (body.onGround()) {
            ground = body.getY();
            if (lifting || run.inFlight(start, end)) fall = STANDING;
        }
        return wanted;
    }

    private static boolean endsInAir(List<Graph.Height> keys, int current) {
        for (int i = current + 1; i < keys.size(); i++) {
            if (keys.get(i).blocks() == 0) return false;
        }
        return true;
    }

    /** A linked move can arrive after its first airborne position. */
    private double supportGap(List<Graph.Height> keys) {
        double peak = 0;
        for (int i = 1; i < keys.size() && keys.get(i).blocks() > 0; i++) {
            peak = Math.max(peak, keys.get(i).blocks());
        }
        double gap =
                Entity.collideBoundingBox(
                                body,
                                new Vec3(0, -peak - EPSILON, 0),
                                body.getBoundingBox(),
                                body.level(),
                                List.of())
                        .y;
        return gap < -peak ? 0 : gap;
    }

    /** Ground below this counts as none: a step climbs down what walking climbs up. */
    private double lowest() {
        return ground - body.maxUpStep();
    }

    /**
     * As far from whoever stands ahead as the move wants it. Only what brings it nearer is cut: if
     * they are nearer already, it stays where it is.
     */
    private Vec3 keep(Run run, Vec3 move, boolean turning) {
        if (run.start() != keptFor) {
            keptFor = run.start();
            distance = Distance.of(run);
        }
        double length = move.horizontalDistance();
        if (distance == 0 || length < 1.0E-6) {
            return move;
        }
        AABB own = body.getBoundingBox();
        double far = 1 + (distance + 1) / length;
        AABB way = own.expandTowards(move.x * far, 0, move.z * far);
        double part =
                Distance.part(own, body.position(), move, distance, crowd.spacing(way, turning));
        return new Vec3(move.x * part, move.y, move.z * part);
    }

    /**
     * In front of whoever stands in the way.
     *
     * @param gap how much room is left to them
     */
    private Vec3 stop(Vec3 move, double gap) {
        AABB own = body.getBoundingBox();
        AABB way = own.expandTowards(move).inflate(0.1, 0, 0.1);
        List<AABB> others = crowd.near(way, false);
        Vec3 before = Steps.stopBefore(own, body.position(), move, others, gap);
        return beside(own, before, others);
    }

    /** Along somebody's side a step is free, but never into them. */
    private static Vec3 beside(AABB own, Vec3 move, List<AABB> others) {
        double x = move.x;
        double z = move.z;
        for (AABB other : others) {
            if (overlap(own, other)) {
                continue;
            }
            if (overlap(own.move(x, 0, 0), other)) {
                x = 0;
            }
            if (overlap(own.move(x, 0, z), other)) {
                z = 0;
            }
        }
        return new Vec3(x, move.y, z);
    }

    /** Seen from above. */
    private static boolean overlap(AABB a, AABB b) {
        return a.minX < b.maxX && a.maxX > b.minX && a.minZ < b.maxZ && a.maxZ > b.minZ;
    }

    /**
     * How far the body gets toward a place under the rules of a step, blocks aside. Toward one out
     * of a step's reach it doesn't set out.
     */
    Vec3 toward(Vec3 place) {
        // Neither of the two changes how far up or down it goes. The move isn't used again after
        // them: Java 25.0.5 lost it there under load, as if it were null.
        Vec3 move = place.subtract(body.position());
        if (!Steps.reaches(move)) {
            // No step goes there, and neither the ground nor the others are looked at on the way.
            return body.position();
        }
        return body.position().add(stop(Steps.stayUp(body, move, lowest()), Steps.GAP));
    }

    /**
     * Somebody may have walked to where a leap comes down, since it was looked at. Then it bends to
     * the nearest free ground, a little in each tick that is left.
     */
    private Vec3 clearing(Run run, Stand before, long tick, Vec3 wanted) {
        Graph.Flight flight = run.part().flight().orElseThrow();
        double lands = Math.max(tick, run.time(flight.land().first()));
        double latest = Math.max(tick, run.time(flight.land().end()));
        Vec3 now = run.stepped(tick);
        Vec3 rest =
                wanted.add(Travel.level(run.stepped(lands).subtract(now), before.yaw()))
                        .multiply(1, 0, 1);
        double deep = Math.max(0, now.y - run.stepped(latest).y - wanted.y) + 0.1;
        WorldRoom room = new WorldRoom(body, crowd);
        Vec3 from = body.position();
        Vec3 spot = from.add(rest);
        AABB below =
                body.getBoundingBox().move(rest).expandTowards(0, -deep, 0).inflate(0.05, 0, 0.05);
        if (crowd.near(below, true).isEmpty() || room.ground(spot, deep).isPresent()) {
            return wanted;
        }
        Vec3 best = null;
        for (int i = 1; i <= 16; i++) {
            best = nearer(room, spot, from.add(rest.scale(1 - i / 16.0)), deep, best);
        }
        for (int i = 0; i < 48; i++) {
            double turn = Math.toRadians(before.yaw() + 45 * (i % 8));
            double away = 0.4 * (1 + i / 8);
            Vec3 beside = new Vec3(-Math.sin(turn) * away, 0, Math.cos(turn) * away);
            best = nearer(room, spot, spot.add(beside), deep, best);
        }
        if (best == null) {
            return wanted;
        }
        Vec3 bend = best.subtract(spot).scale(1 / Math.max(1, Math.ceil(lands - tick) + 1));
        double length = bend.length();
        return wanted.add(length > BEND ? bend.scale(BEND / length) : bend);
    }

    private static Vec3 nearer(WorldRoom room, Vec3 spot, Vec3 at, double deep, Vec3 best) {
        if (best != null && best.distanceToSqr(spot) <= at.distanceToSqr(spot)) {
            return best;
        }
        OptionalDouble ground = room.ground(at, deep);
        boolean fits = ground.isPresent() && room.fits(new Vec3(at.x, ground.getAsDouble(), at.z));
        return fits ? at : best;
    }

    /**
     * What slows the player shortens a step too. What speeds them up doesn't lengthen it, and
     * neither sprinting nor the slowing of an attack itself counts.
     */
    private double slowness() {
        double part = body.isInWater() || body.isInLava() ? IN_LIQUID : 1;
        AttributeInstance speed = body.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return part;
        }
        double value = speed.getValue();
        for (ResourceLocation id : new ResourceLocation[] {SPRINTING, Swings.SLOW}) {
            AttributeModifier modifier = speed.getModifier(id);
            if (modifier != null && modifier.amount() > -0.99) {
                value /= 1 + modifier.amount();
            }
        }
        return part * Math.clamp(value / body.getAbilities().getWalkingSpeed(), 0.0, 1.0);
    }

    /** What a tick makes of the speed upward, as the game has it for walking and wading. */
    static double falls(Player body, double fall) {
        if (body.isInWater() || body.isInLava()) {
            return Math.max(-0.1, fall * 0.8 - 0.02);
        }
        var levitation = body.getEffect(MobEffects.LEVITATION);
        if (levitation != null) {
            return (fall + (0.05 * (levitation.getAmplifier() + 1) - fall) * 0.2) * 0.98;
        }
        double gravity = body.getGravity();
        if (fall <= 0 && body.hasEffect(MobEffects.SLOW_FALLING)) {
            gravity = Math.min(gravity, 0.01);
        }
        return (fall - gravity) * 0.98;
    }
}
