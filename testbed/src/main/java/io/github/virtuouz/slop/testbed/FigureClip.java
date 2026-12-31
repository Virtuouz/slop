package io.github.virtuouz.slop.testbed;

import com.google.gson.Gson;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A film-only player drawing in Combat model coordinates, measured from the floor. */
record FigureClip(
        List<FootPlant> plants,
        float[] origin,
        Map<String, List<float[]>> tracks,
        Map<String, String> parents,
        List<Box> boxes,
        Map<String, Integer> colors,
        Map<String, String> props,
        List<Remnant> remnants) {
    // Freeze at departure even when a pickup starts halfway through the fade.
    record Remnant(float sample, float start, float pale, float fade, float end) {
        int tint(float tick) {
            if (tick < start || tick >= end) return 0;
            float u = Math.clamp((tick - start) / (pale - start), 0f, 1f);
            float tail = Math.min(1, (end - tick) / (end - fade));
            return (Math.round((245 - 99 * u) * tail) << 24)
                    | (Math.round(13 + 223 * u) << 16)
                    | (Math.round(4 + 208 * u) << 8)
                    | Math.round(25 + 230 * u);
        }
    }

    FigureClip(
            float[] origin,
            Map<String, List<float[]>> tracks,
            Map<String, String> parents,
            List<Box> boxes,
            Map<String, Integer> colors,
            Map<String, String> props) {
        this(List.of(), origin, tracks, parents, boxes, colors, props, List.of());
    }

    FigureClip withProps(Map<String, String> mounts) {
        return new FigureClip(plants, origin, tracks, parents, boxes, colors, mounts, remnants);
    }

    record Box(String joint, float[] center, float[] size, int color) {}

    static FigureClip read(String json) {
        var clip = new Gson().fromJson(json, FigureClip.class);
        for (var keys : clip.tracks.values()) {
            float last = -1;
            if (keys.isEmpty()) throw new IllegalArgumentException("Missing figure keys");
            for (float[] key : keys) {
                if (key.length != 8 || !(key[0] > last))
                    throw new IllegalArgumentException("Expected increasing tick, xyz, xyzw");
                for (float value : key)
                    if (!Float.isFinite(value)) throw new IllegalArgumentException("Nonfinite key");
                if (Math.abs(turn(key).lengthSquared() - 1) > .001f)
                    throw new IllegalArgumentException("Expected unit rotation");
                last = key[0];
            }
        }
        FootPlant.check(clip.plants);
        return clip;
    }

    private static Quaternionf turn(float[] key) {
        return new Quaternionf(key[4], key[5], key[6], key[7]);
    }

    private static Vector3f place(float[] key) {
        return new Vector3f(key[1], key[2], key[3]);
    }

    private Limb sample(String name, float tick) {
        var keys = tracks.get(name);
        if (keys == null) return new Limb(new Vector3f(), new Quaternionf(), Bend.NONE);
        int i = 0;
        while (i + 1 < keys.size() && keys.get(i + 1)[0] <= tick) i++;
        float[] a = keys.get(i);
        float[] b = keys.get(Math.min(i + 1, keys.size() - 1));
        float u = a == b ? 0 : Math.max(0, (tick - a[0]) / (b[0] - a[0]));
        return new Limb(
                place(a).lerp(place(b), u), turn(a).slerp(turn(b), u).normalize(), Bend.NONE);
    }

    private float angle(String name, float tick) {
        var q = sample(name, tick).turn();
        return (float) Math.IEEEremainder(2 * Math.atan2(q.x, q.w), 2 * Math.PI);
    }

    private static Limb attach(Limb parent, Limb child) {
        return new Limb(
                parent.point(new Vector3f(child.at())), parent.end().mul(child.turn()), Bend.NONE);
    }

    FootPlant.Space space() {
        return new FootPlant.Space(origin, FootPlant.PIXEL);
    }

    FootPlant.Step raw(String foot, float tick) {
        int side = foot.equals("r") ? -1 : 1;
        var thigh = sample("hips", tick).point(new Vector3f(1.9f * side, 0, 0));
        var leg =
                new Limb(
                        thigh,
                        sample("leg_" + foot, tick).turn(),
                        new Bend(angle("knee_" + foot, tick), 6, 0));
        return new FootPlant.Step(
                leg,
                new Limb(
                        leg.point(new Vector3f(0, 9, 0)),
                        leg.end().mul(sample("ankle_" + foot, tick).turn()),
                        Bend.NONE));
    }

    FootPlant.Step step(String foot, float tick) {
        return FootPlant.apply(plants, foot, tick, raw(foot, tick), space(), this::raw);
    }

    Map<String, Limb> pose(float tick) {
        var parts = new HashMap<String, Limb>();
        Limb hips = sample("hips", tick);
        parts.put("hips", hips);
        var chest = sample("chest", tick).turn();
        var spine = Bend.torso(hips.turn(), sample("waist", tick).turn(), chest);
        var neck = Stance.neck(hips.at(), chest, spine);
        parts.put("chest", new Limb(neck, chest, spine));
        var head = sample("head", tick);
        parts.put("head", new Limb(chest.transform(head.at()).add(neck), head.turn(), Bend.NONE));
        for (int side : new int[] {-1, 1}) {
            String s = side < 0 ? "_r" : "_l";
            var shoulder =
                    chest.transform(sample("shoulder" + s, tick).at().add(5 * side, 2, 0))
                            .add(neck);
            var arm =
                    new Limb(
                            shoulder,
                            sample("arm" + s, tick).turn(),
                            new Bend(angle("elbow" + s, tick), 4, 0));
            if (side == 1 && tracks.containsKey("support")) {
                var target = parts.get("blade_r").point(sample("support", tick).at());
                arm =
                        Limb.reach(
                                shoulder,
                                target,
                                Skeleton.ARM,
                                4,
                                true,
                                arm.turn().transform(new Vector3f(0, 0, 1)),
                                side);
            }
            arm = arm.wrist(sample("wrist" + s, tick).turn(), side);
            parts.put("arm" + s, arm);
            var hand = new Limb(Skeleton.fist(arm, side), arm.end(), Bend.NONE);
            parts.put("hand" + s, hand);
            var blade = sample("blade" + s, tick);
            parts.put(
                    "blade" + s,
                    new Limb(
                            blade.turn().transform(blade.at()).add(hand.at()),
                            blade.turn(),
                            Bend.NONE));
            var step = step(side < 0 ? "r" : "l", tick);
            parts.put("leg" + s, step.leg());
            parts.put("foot" + s, step.boot());
        }
        // Mount loose parts from the chest pivot, before the spine starts to curve.
        parents.forEach((name, parent) -> {
            var base = parts.get(parent);
            if (base == null || parts.containsKey(name))
                throw new IllegalArgumentException("Bad figure attachment " + name);
            parts.put(
                    name, attach(new Limb(base.at(), base.turn(), Bend.NONE), sample(name, tick)));
        });
        return parts;
    }
}
