package io.github.virtuouz.slop.combat.impl.move.travel;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.combat.impl.Steps;
import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Room;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.engine.Course;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Flat floor, one target, optional solid plane. Shares the player's step and spacing rules. */
public final class SampleField implements Field, Room, Crowd {
    private final double wall;
    private final double aside;
    private final double distance;
    private int tick;
    private Stand stand = new Stand(Vec3.ZERO, 0, 0);

    public SampleField(JsonObject fixture) {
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

    public Footing move(Course course, int end) {
        tick = end;
        var before = stand;
        Vec3 feet = stand.feet();
        var own = new AABB(-0.3, 0, -0.3, 0.3, 1.8, 0.3).move(feet);
        course.look(stand, this, end);
        course.pass(run -> Pass.find(run, before, own, 0.6, this, this));
        var run = course.run();
        var step = Travel.wanted(run, stand, end);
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
        stand = new Stand(new Vec3(at.x, Math.max(0, at.y), Math.min(at.z, wall - 0.3)), 0, 0);
        return new Footing(end, before, stand, stand.feet().y == 0);
    }
}
