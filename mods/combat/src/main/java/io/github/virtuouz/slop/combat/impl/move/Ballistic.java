package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Launch is on the clip clock. Impulses count game ticks since takeoff. */
public record Ballistic(
        Graph.Place launch,
        double gravity,
        List<Graph.Place> impulses,
        double apex,
        double fall,
        double landing) {
    static final Codec<Ballistic> CODEC =
            Codecs.record(
                    b ->
                            b.group(
                                            Graph.Place.CODEC
                                                    .fieldOf("launch")
                                                    .forGetter(Ballistic::launch),
                                            Codecs.field(
                                                            "gravity",
                                                            Double.MIN_VALUE,
                                                            Double.MAX_VALUE)
                                                    .optionalFieldOf("gravity", .08)
                                                    .forGetter(Ballistic::gravity),
                                            Graph.Place.KEYS
                                                    .optionalFieldOf("impulses", List.of())
                                                    .forGetter(Ballistic::impulses),
                                            Codecs.tick("apex").forGetter(Ballistic::apex),
                                            Codecs.tick("fall").forGetter(Ballistic::fall),
                                            Codecs.tick("landing").forGetter(Ballistic::landing))
                                    .apply(b, Ballistic::new),
                    Ballistic::problem);

    private String problem() {
        if (!(launch.tick() >= 0 && launch.tick() < apex && apex < fall && fall < landing))
            return "expected launch < apex < fall < landing";
        if (launch.at().y <= 0) return "launch needs upward speed";
        double last = 0;
        for (var impulse : impulses) {
            if (impulse.tick() <= last || position(impulse.tick()).y <= 0)
                return "impulses must be in increasing order during flight";
            last = impulse.tick();
        }
        double duration = descent(0);
        if (!(duration > peak() && duration <= Graph.LONGEST)
                || !(position(duration).length() <= Graph.FARTHEST)
                || !(position(peak()).y <= Graph.FARTHEST))
            return "flight exceeds world or clock representation";
        return null;
    }

    public Vec3 position(double t) {
        Vec3 at = launch.at().scale(t).add(0, -.5 * gravity * t * t, 0);
        for (var impulse : impulses) {
            if (impulse.tick() >= t) break;
            at = at.add(impulse.at().scale(t - impulse.tick()));
        }
        return at;
    }

    public Vec3 velocity(double t) {
        Vec3 v = launch.at().add(0, -gravity * t, 0);
        for (var impulse : impulses) {
            if (impulse.tick() > t) break;
            v = v.add(impulse.at());
        }
        return v;
    }

    /** Highest vertex, including a reversal at an impulse. */
    public double peak() {
        double best = 0;
        double start = 0;
        for (var impulse : impulses) {
            double t = Math.clamp(start + velocity(start).y / gravity, start, impulse.tick());
            if (position(t).y > position(best).y) best = t;
            start = impulse.tick();
        }
        double t = start + Math.max(0, velocity(start).y / gravity);
        return position(t).y > position(best).y ? t : best;
    }

    /** Last descending intersection with a floor, relative to launch. */
    public double descent(double floor) {
        for (int i = impulses.size() - 1; i >= -1; i--) {
            double start = i < 0 ? 0 : impulses.get(i).tick();
            double v = velocity(start).y;
            double t =
                    start
                            + (v + Math.sqrt(v * v + 2 * gravity * (position(start).y - floor)))
                                    / gravity;
            if (t >= start && (i + 1 == impulses.size() || t <= impulses.get(i + 1).tick()))
                return t;
        }
        return Double.NaN;
    }

    /** Keep the wind-up and recovery. A lower floor adds time to the fall alone. */
    public Timing clock(Timing base, double duration) {
        double top = peak();
        double down =
                top + Math.min(duration - top, descent(0) - top) * (fall - apex) / (landing - apex);
        double begin = base.real(launch.tick());
        var file = new ArrayList<Double>();
        var real = new ArrayList<Double>();
        for (int i = 0; i < base.file().size(); i++) {
            if (base.file().get(i) >= launch.tick()) break;
            file.add(base.file().get(i));
            real.add(base.real().get(i));
        }
        file.addAll(List.of(launch.tick(), apex, fall, landing));
        real.addAll(List.of(begin, begin + top, begin + down, begin + duration));
        double offset = begin + duration - base.real(landing);
        for (int i = 0; i < base.file().size(); i++) {
            if (base.file().get(i) <= landing) continue;
            file.add(base.file().get(i));
            real.add(offset + base.real().get(i));
        }
        return new Timing(List.copyOf(file), List.copyOf(real));
    }
}
