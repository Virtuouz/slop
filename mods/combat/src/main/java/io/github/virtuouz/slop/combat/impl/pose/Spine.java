package io.github.virtuouz.slop.combat.impl.pose;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Cross sections of the torso in chest space. Keep the shoulders and belt rigid. */
public record Spine(Quaternionf waist, Quaternionf belt, float middleAngle, float beltAngle) {
    public Spine(Quaternionf waist, Quaternionf belt) {
        this(waist, belt, Float.NaN, Float.NaN);
    }

    static Spine of(Bend bend) {
        if (bend.spine() != null) return bend.spine();
        return new Spine(new Quaternionf(), bend.rotation(12));
    }

    Spine mix(Spine to, float how) {
        return new Spine(
                new Quaternionf(waist).slerp(to.waist, how),
                new Quaternionf(belt).slerp(to.belt, how));
    }

    Quaternionf rotation(float y) {
        if (Float.isFinite(middleAngle)) {
            if (y <= 2) return new Quaternionf();
            if (y >= 10) return new Quaternionf(belt);
            // Swing changes the centre line. Twist about that line follows
            // the signed angles from the clip, including during a spin.
            var upper = new Quaternionf(waist).rotateY(-middleAngle);
            if (y < 6) {
                float u = (y - 2) / 4;
                return new Quaternionf().slerp(upper, u).rotateY(middleAngle * u);
            }
            float u = (y - 6) / 4;
            return upper.slerp(new Quaternionf(belt).rotateY(-beltAngle), u)
                    .rotateY(middleAngle + (beltAngle - middleAngle) * u);
        }
        return y < 6
                ? new Quaternionf().slerp(waist, Math.clamp((y - 2) / 4, 0, 1))
                : new Quaternionf(waist).slerp(belt, Math.clamp((y - 6) / 4, 0, 1));
    }

    /** Walk down the centre line one pixel at a time, then across the section. */
    Vector3f move(Vector3f p) {
        float y = p.y;
        if (y <= 2) return p;
        rotation(y).transform(p.set(p.x, 0, p.z));
        p.y += 2;
        Vector3f step = new Vector3f();
        for (int i = 2; i < 10 && i < y; i++) {
            float length = Math.min(1, y - i);
            p.add(rotation(i + length / 2).transform(step.set(0, length, 0)));
        }
        if (y > 10) p.add(belt.transform(step.set(0, y - 10, 0)));
        return p;
    }
}
