package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import java.util.ArrayList;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Closed contact interval. Targets are world sole centres, never offsets from the moving hip. */
record FootPlant(String foot, float from, float to, float[] at, float roll) {
    static final float PIXEL = .9375f / 16;

    FootPlant {
        if (!("r".equals(foot) || "l".equals(foot))
                || !(from >= 0 && to > from && roll >= 0 && Float.isFinite(to + roll))
                || (at != null && (at.length != 3 || !new Vector3f(at).isFinite())))
            throw new IllegalArgumentException(
                    "Expected foot r/l, increasing ticks and optional xyz");
    }

    interface Motion {
        Step sample(String foot, float tick);
    }

    record Step(Limb leg, Limb boot) {
        Vector3f sole() {
            return boot.point(new Vector3f(0, 3, 0));
        }
    }

    record Space(float[] origin, float pixel) {
        Vector3f world(Vector3f model) {
            return new Vector3f(model).mul(pixel, -pixel, -pixel).add(new Vector3f(origin));
        }

        Vector3f model(float[] world) {
            return new Vector3f(world).sub(new Vector3f(origin)).div(pixel, -pixel, -pixel);
        }
    }

    static void check(List<FootPlant> spans) {
        if (spans == null) return;
        for (String side : List.of("r", "l")) {
            float last = Float.NEGATIVE_INFINITY;
            for (var span : spans) {
                if (!span.foot.equals(side)) continue;
                if (span.from - span.roll <= last)
                    throw new IllegalArgumentException("Overlapping plants or rolls on " + side);
                last = span.to + span.roll;
            }
        }
    }

    static Step apply(
            List<FootPlant> spans, String side, float tick, Step raw, Space space, Motion motion) {
        if (spans != null) {
            for (var span : spans) {
                if (span.foot.equals(side)
                        && tick >= span.from - span.roll
                        && tick <= span.to + span.roll)
                    return span.solve(tick, raw, space, motion.sample(side, span.from));
            }
        }
        return raw;
    }

    private Step solve(float tick, Step raw, Space space, Step landing) {
        var mark = at == null ? landing.sole() : space.model(at);
        var forward = landing.boot.turn().transform(new Vector3f(0, 0, -1));
        float yaw = (float) Math.atan2(-forward.x, -forward.z);
        var flat = new Quaternionf().rotationY(yaw);
        float phase = roll == 0 ? 0 : (tick - Math.clamp(tick, from, to)) / roll;
        float u = Math.abs(phase);
        float fade = u * u * (3 - 2 * u);
        // Rotate about the back edge on arrival and the front edge on departure.
        float edge = phase < 0 ? 2.1f : -2.3f;
        var turn = new Quaternionf(flat).rotateX(phase * .55f);
        var target =
                mark.add(flat.transform(new Vector3f(0, 0, edge)))
                        .sub(turn.transform(new Vector3f(0, 3, edge)));
        var pole = raw.leg.turn().transform(new Vector3f(0, 0, -1));
        var leg = Limb.reach(raw.leg.at(), target, 9, 6, false, pole, 0);
        if (fade > 0) {
            leg = leg.mix(raw.leg, fade);
            turn.slerp(raw.boot.turn(), fade);
        }
        return new Step(leg, new Limb(leg.point(new Vector3f(0, 9, 0)), turn, Bend.NONE));
    }

    // Sample the original performance. A low foot moving quickly may be an intentional skid.
    static List<FootPlant> detect(
            Motion motion,
            Space space,
            float floor,
            float end,
            float interval,
            float low,
            float speed) {
        if (!(interval > 0
                && Float.isFinite(interval)
                && end >= 0
                && Float.isFinite(end / interval)
                && end / interval < Integer.MAX_VALUE))
            throw new IllegalArgumentException("Invalid sample range");
        var spans = new ArrayList<FootPlant>();
        for (String side : List.of("r", "l")) {
            Vector3f previous = null;
            int start = 0;
            int count = (int) (end / interval);
            for (int i = 0; i <= count; i++) {
                float t = i * interval;
                var point = space.world(motion.sample(side, t).sole());
                boolean near = Math.abs(point.y - floor) <= low;
                if (previous == null || !near || point.distance(previous) > speed * interval) {
                    if (previous != null && i - start >= 3)
                        spans.add(
                                new FootPlant(side, start * interval, (i - 1) * interval, null, 0));
                    start = i;
                }
                previous = near ? point : null;
            }
            if (previous != null && count - start >= 2)
                spans.add(new FootPlant(side, start * interval, count * interval, null, 0));
        }
        return spans;
    }

    /** Maximum 3D excursion from first contact, including the last tick. */
    float slide(Motion motion, Space space, float interval) {
        if (!(interval > 0
                && Float.isFinite(interval)
                && (to - from) / interval < Integer.MAX_VALUE))
            throw new IllegalArgumentException("Invalid slide interval");
        var first = motion.sample(foot, from).sole();
        float worst = 0;
        int count = (int) Math.ceil((to - from) / interval);
        for (int i = 1; i <= count; i++) {
            float t = i == count ? to : Math.min(to, from + i * interval);
            worst = Math.max(worst, first.distance(motion.sample(foot, t).sole()) * space.pixel);
        }
        return worst;
    }
}
