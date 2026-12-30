package io.github.virtuouz.slop.combat.impl.move;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Accepted movement within the server tick ending at tick. Times are absolute. */
public record Footing(
        long tick, Stand from, Stand to, boolean ground, double begin, double end, Vec3 requested) {
    public Footing(long tick, Stand from, Stand to, boolean ground) {
        this(tick, from, to, ground, tick - 1, tick, to.feet().subtract(from.feet()));
    }

    /** Where the body was along this straight segment. */
    public Stand at(double time) {
        return from.toward(to, Math.clamp((time - begin) / (end - begin), 0.0, 1.0));
    }

    /**
     * Sweep bounds speed by the difference over one tick. Extend this straight line for that
     * calculation only. Sample it strictly between the two accepted times.
     */
    public Footing forSweep() {
        if (begin == tick - 1 && end == tick) return this;
        double duration = end - begin;
        return new Footing(
                tick,
                from.toward(to, (tick - 1 - begin) / duration),
                from.toward(to, (tick - begin) / duration),
                ground);
    }

    /** A clipped axis stops early. The other axis can still slide along the wall. */
    public List<Footing> segments() {
        Vec3 actual = to.feet().subtract(from.feet());
        double x = fraction(requested.x, actual.x);
        double z = fraction(requested.z, actual.z);
        if (x == 1 && z == 1) return List.of(this);
        List<Footing> path = new ArrayList<>(3);
        Stand last = from;
        double previous = 0;
        for (double part : new double[] {Math.min(x, z), Math.max(x, z), 1}) {
            if (part <= previous) continue;
            double stop = part == 1 ? end : begin + part * (end - begin);
            double start = begin + previous * (end - begin);
            if (stop <= start) continue;
            Stand next =
                    part == 1
                            ? to
                            : from.toward(to, part)
                                    .at(
                                            from.feet()
                                                    .add(
                                                            actual.x * Math.min(1, part / x),
                                                            actual.y * part,
                                                            actual.z * Math.min(1, part / z)));
            path.add(
                    new Footing(
                            tick,
                            last,
                            next,
                            ground,
                            start,
                            stop,
                            requested.scale(part - previous)));
            previous = part;
            last = next;
        }
        return path;
    }

    private static double fraction(double wanted, double actual) {
        if (Math.abs(wanted) - Math.abs(actual) < 1e-8 || actual * wanted <= 0) return 1;
        return actual / wanted;
    }
}
