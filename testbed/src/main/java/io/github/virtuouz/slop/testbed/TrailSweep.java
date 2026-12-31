package io.github.virtuouz.slop.testbed;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;
import net.minecraft.world.phys.Vec3;

/** Sample both boundaries on the motion clock, independently of render rate. */
final class TrailSweep {
    private TrailSweep() {}

    record Edge(Vec3 inside, Vec3 tip) {
        Vec3 point(double distance) {
            return tip.add(inside.subtract(tip).normalize().scale(distance));
        }
    }

    record Sample(double time, Edge edge) {}

    static List<Sample> sample(double start, double end, DoubleFunction<Edge> path) {
        List<Sample> samples = new ArrayList<>();
        if (start >= end) return samples;
        Sample last = new Sample(start, path.apply(start));
        samples.add(last);
        // Don't let a whole revolution hide between two tests for curvature.
        int count = (int) Math.ceil((end - start) * 12);
        for (int i = 1; i <= count; i++) {
            double t = i == count ? end : start + (end - start) * i / count;
            Sample next = new Sample(t, path.apply(t));
            split(samples, path, last, next, 0);
            last = next;
        }
        return samples;
    }

    private static void split(
            List<Sample> out, DoubleFunction<Edge> path, Sample a, Sample b, int depth) {
        double t = (a.time + b.time) / 2;
        Edge mid = path.apply(t);
        if (depth < 7
                && (bends(a.edge.tip, mid.tip, b.edge.tip)
                        || bends(a.edge.inside, mid.inside, b.edge.inside))) {
            Sample m = new Sample(t, mid);
            split(out, path, a, m, depth + 1);
            split(out, path, m, b, depth + 1);
        } else {
            out.add(b);
        }
    }

    private static boolean bends(Vec3 a, Vec3 mid, Vec3 b) {
        return a.lerp(b, .5).distanceToSqr(mid) > 0.001 * 0.001;
    }
}
