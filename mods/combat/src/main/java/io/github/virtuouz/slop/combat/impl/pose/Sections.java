package io.github.virtuouz.slop.combat.impl.pose;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Two measured cross sections in the local frame of a model part. */
public record Sections(
        float joint,
        float end,
        Vector3f middle,
        Vector3f tip,
        Quaternionf lower,
        Quaternionf last) {
    public Vector3f move(Vector3f p) {
        float y = p.y;
        var q = rotation(y);
        q.transform(p.set(p.x, 0, p.z));
        if (y < 0) return p.add(0, y, 0);
        if (y < joint) return p.fma(y / joint, middle);
        if (y >= end) return p.add(tip).add(q.transform(new Vector3f(0, y - end, 0)));
        float u = (y - joint) / (end - joint);
        return p.fma(1 - u, middle).fma(u, tip);
    }

    public Quaternionf rotation(float y) {
        if (y <= 0) return new Quaternionf();
        if (y >= end) return new Quaternionf(last);
        if (y <= joint) return between(new Quaternionf(), lower, y / joint);
        return between(lower, last, (y - joint) / (end - joint));
    }

    // Signs already follow the take. Never choose a new arc at the half turn.
    private static Quaternionf between(Quaternionf a, Quaternionf b, float u) {
        var q = new Quaternionf();
        q.set(
                a.x + (b.x - a.x) * u,
                a.y + (b.y - a.y) * u,
                a.z + (b.z - a.z) * u,
                a.w + (b.w - a.w) * u);
        return q.lengthSquared() < 1e-7f ? new Quaternionf(a) : q.normalize();
    }

    private Sections read(Bend b) {
        return b.sections() != null
                ? b.sections()
                : new Sections(
                        joint,
                        end,
                        b.move(new Vector3f(0, joint, 0)),
                        b.move(new Vector3f(0, end, 0)),
                        b.rotation(joint),
                        b.end(new Quaternionf()));
    }

    static Bend shift(Bend at, Bend from, Bend to, float weight) {
        var ref =
                at.sections() != null
                        ? at.sections()
                        : from.sections() != null ? from.sections() : to.sections();
        var a = ref.read(at);
        var b = ref.read(from);
        var c = ref.read(to);
        return new Bend(
                0,
                ref.joint,
                0,
                null,
                0,
                null,
                new Sections(
                        ref.joint,
                        ref.end,
                        Stance.mended(a.middle, b.middle, c.middle, weight),
                        Stance.mended(a.tip, b.tip, c.tip, weight),
                        Stance.mended(a.lower, b.lower, c.lower, weight),
                        Stance.mended(a.last, b.last, c.last, weight)));
    }
}
