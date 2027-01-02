package io.github.virtuouz.slop.combat.impl.clip;

import io.github.virtuouz.slop.combat.impl.move.Track;
import java.util.ArrayList;
import java.util.Map;
import java.util.TreeSet;
import org.joml.Quaternionf;

/** Signed axial turns relative to the chest, lifted once along the clip timeline. */
public record TorsoTurns(Track offsets, Track angles) {
    private static final double LIMIT = Math.toRadians(75);

    static TorsoTurns read(Map<String, Track> body) {
        var times = new TreeSet<Float>();
        for (String joint : new String[] {"hips", "chest", "waist"}) {
            var track = body.get(joint);
            if (track != null) for (var k : track.keys()) times.add(k.tick());
        }
        var angles = new ArrayList<Track.Key>();
        var keys = new ArrayList<Track.Key>();
        double belt = 0, middle = 0;
        boolean changed = false;
        for (float t : times) {
            var chest = Rig.turn(body.get("chest").at(t).turn()).conjugate();
            belt = next(chest, body.get("hips"), t, belt);
            middle =
                    body.containsKey("waist")
                            ? next(chest, body.get("waist"), t, middle)
                            : belt / 2;
            double bounded = share(belt);
            double lower = bounded - belt;
            double upper = share(middle - belt / 2) + bounded / 2 - middle;
            changed |= Math.abs(lower) + Math.abs(upper) > 1e-6;
            angles.add(new Track.Key(t, (float) bounded, (float) (middle + upper), 0, 0, 0, 0, 1));
            keys.add(new Track.Key(t, (float) lower, (float) upper, 0, 0, 0, 0, 1));
        }
        return new TorsoTurns(changed ? new Track(keys) : null, changed ? new Track(angles) : null);
    }

    private static double next(Quaternionf inverse, Track track, float t, double last) {
        var local = new Quaternionf(inverse).mul(Rig.turn(track.at(t).turn()));
        double angle = 2 * Math.atan2(local.y, local.w);
        return last + Math.IEEEremainder(angle - last, 2 * Math.PI);
    }

    // A complete spin must meet the next take at neutral. Bring the pelvis
    // through the turn with the upper body, easing both sides of the limit.
    private static double share(double angle) {
        double phase = Math.IEEEremainder(angle, 2 * Math.PI);
        double a = Math.abs(phase);
        double start = Math.toRadians(60);
        if (a <= start) return phase;
        double u = (a - start) / (Math.PI - start);
        double v = 1 - u;
        double value = v * v * (start * (1 + 2 * u) + (Math.PI - start) * u);
        return Math.copySign(Math.min(LIMIT, value), phase);
    }

    public void apply(double tick, boolean mirrored, Quaternionf belt, Quaternionf waist) {
        if (offsets == null) return;
        var off = offsets.at(tick).place();
        float sign = mirrored ? -1 : 1;
        belt.rotateY(sign * (float) off.x);
        waist.rotateY(sign * (float) off.y);
    }
}
