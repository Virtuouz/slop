package io.github.virtuouz.slop.combat.impl.move.travel;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.combat.impl.Steps;
import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Room;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.engine.Course;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Flat floor, one target, optional solid plane. Shares the player's step and spacing rules. */
public final class SampleField implements Field, Room, Crowd {
    private final JsonObject fixture;
    private final double wall;
    private final double aside;
    private final double distance;
    private int tick;
    private Stand stand = new Stand(Vec3.ZERO, 0, 0);

    public SampleField(JsonObject fixture) {
        this.fixture = fixture;
        wall = fixture.has("wall") ? fixture.get("wall").getAsDouble() : Double.POSITIVE_INFINITY;
        aside =
                fixture.has("step_aside")
                        ? fixture.get("step_aside").getAsDouble()
                        : Double.POSITIVE_INFINITY;
        distance = fixture.has("distance") ? fixture.get("distance").getAsDouble() : 2;
    }

    public Stand stand() {
        return stand;
    }

    public Vec3 target(double time) {
        return new Vec3(2 * Math.clamp(time - aside, 0, 1), 0, distance);
    }

    private AABB box(double time) {
        return new AABB(-0.3, 0, -0.3, 0.3, 1.95, 0.3).move(target(time));
    }

    @Override
    public List<Target> near(AABB area) {
        return List.of(new Target(1, box(tick - 1), box(tick)));
    }

    @Override
    public List<AABB> near(AABB area, boolean landing) {
        return List.of(box(tick - 1));
    }

    @Override
    public List<Body> bodies(AABB area) {
        return List.of(new Body(1, box(tick - 1), true));
    }

    @Override
    public boolean clear(Vec3 from, Vec3 to) {
        return from.z < wall && to.z < wall;
    }

    @Override
    public double eyes() {
        return 1.62;
    }

    @Override
    public boolean fits(Vec3 feet) {
        return feet.z + 0.3 <= wall && feet.y >= 0;
    }

    @Override
    public OptionalDouble ground(Vec3 feet, double deep) {
        return feet.y <= deep && fits(feet) ? OptionalDouble.of(0) : OptionalDouble.empty();
    }

    private final List<Footing> path = new ArrayList<>();
    private boolean wallHit;
    private boolean moved;

    private double trim;
    private double remaining;

    // Replay an accepted Walk factor by visit. Only a live player can make a trim offer.
    public void entered(Run run, int visit) {
        var factors = fixture.getAsJsonObject("trim_scale");
        var key = Integer.toString(visit);
        trim = factors != null && factors.has(key) ? factors.get(key).getAsDouble() : 1;
        remaining =
                run.plan().profile().rules().orElseThrow().nodes().get(run.node()).motion().trim();
        if (trim != 1
                && (!Double.isFinite(trim)
                        || trim < 1
                        || remaining == 0
                        || run.part().pass().isPresent()
                        || run.part().flight().isPresent()))
            throw new IllegalArgumentException("Invalid trim_scale for visit " + visit);
        wallHit = false;
        moved = false;
    }

    public boolean wallHit() {
        return wallHit;
    }

    public boolean moved() {
        return moved;
    }

    public Stand at(double time) {
        for (var segment : path) if (time <= segment.end()) return segment.at(time);
        return stand;
    }

    public Footing start(Course course, int end) {
        path.clear();
        moved = false;
        prepare(course, end);
        return new Footing(end, stand, stand, stand.feet().y == 0);
    }

    public Footing segment(Run run, Stand before, double from, double to) {
        var wanted = Travel.gone(run, from, to, before.yaw());
        if (trim != 1) {
            wanted = wanted.multiply(trim, 1, trim);
            remaining -= wanted.horizontalDistance();
            if (remaining < -1e-6)
                throw new IllegalArgumentException(
                        "trim_scale exceeds motion.trim for " + run.node());
        }
        // Spread measured jump displacement over the tick, even across a fractional exit.
        var rise = fixture.getAsJsonObject("rise");
        var key = Integer.toString(tick - 1);
        if (rise != null && rise.has(key) && run.part().flight().isEmpty()) {
            wanted = wanted.add(0, rise.get(key).getAsDouble() * (to - from), 0);
        }
        accept(run, wanted);
        moved |= stand.feet().subtract(before.feet()).horizontalDistanceSqr() > 1e-8;
        var footing = new Footing(tick, before, stand, stand.feet().y == 0, from, to, wanted);
        path.addAll(footing.segments());
        return footing;
    }

    private void prepare(Course course, int end) {
        tick = end;
        var before = stand;
        Vec3 feet = stand.feet();
        var own = new AABB(-0.3, 0, -0.3, 0.3, 1.8, 0.3).move(feet);
        course.look(stand, this, end);
        course.pass(run -> Pass.find(run, before, own, 0.6, this, this));
    }

    public Footing move(Course course, int end) {
        prepare(course, end);
        var before = stand;
        var run = course.run();
        accept(run, Travel.wanted(run, stand, end));
        return new Footing(end, before, stand, stand.feet().y == 0);
    }

    private void accept(Run run, Vec3 step) {
        var feet = stand.feet();
        var own = new AABB(-0.3, 0, -0.3, 0.3, 1.8, 0.3).move(feet);
        if (!run.passes() && step.horizontalDistance() > 1E-6) {
            double part = Distance.part(own, feet, step, Distance.of(run), List.of(box(tick - 1)));
            step = step.multiply(part, 1, part);
        }
        step =
                Steps.stopBefore(
                        own,
                        feet,
                        step,
                        List.of(box(tick - 1)),
                        run.passes() ? Pass.NEAR : Steps.GAP);
        Vec3 at = feet.add(step);
        wallHit |= at.z > wall - 0.3;
        stand = new Stand(new Vec3(at.x, Math.max(0, at.y), Math.min(at.z, wall - 0.3)), 0, 0);
    }
}
