package io.github.virtuouz.slop.bosses.client.move;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;

/** Bends arms and legs so that their ends are where they should be. In the model's own pixels. */
final class Limbs {
    private Limbs() {}

    static Vector3f pivot(GeoBone bone) {
        return new Vector3f(bone.getPivotX(), bone.getPivotY(), bone.getPivotZ());
    }

    /** What a bone and those above it do to a point of the model now. */
    static Matrix4f carried(GeoBone bone) {
        Matrix4f above = bone.getParent() == null ? new Matrix4f() : carried(bone.getParent());
        return Joint.of(bone).under(above, bone);
    }

    /** Where its joint is now. */
    static Vector3f spot(GeoBone bone) {
        return carried(bone).transformPosition(pivot(bone));
    }

    static Quaternionf facing(GeoBone bone) {
        return carried(bone).getNormalizedRotation(new Quaternionf());
    }

    /** Turns a bone so that it faces this way in the model, whatever carries it. */
    static void face(GeoBone bone, Quaternionf way) {
        Quaternionf above =
                bone.getParent() == null ? new Quaternionf() : facing(bone.getParent());
        Joint.turn(bone, above.conjugate().mul(way));
    }

    /** Turns a bone and all on it about its joint. */
    private static void turn(GeoBone bone, Quaternionf by) {
        face(bone, new Quaternionf(by).mul(facing(bone)));
    }

    /**
     * Brings the end of a limb to a place, or as near as it gets. It bends as it was bent.
     *
     * @return how far it still is from there, as a way
     */
    static Vector3f reach(GeoBone upper, GeoBone lower, GeoBone end, Vector3f to) {
        Vector3f a = spot(upper);
        Vector3f b = spot(lower);
        Vector3f c = spot(end);
        float first = a.distance(b);
        float second = b.distance(c);
        float far =
                Math.clamp(
                        a.distance(to),
                        Math.abs(first - second) * 1.01F + 0.01F,
                        (first + second) * 0.999F);
        Vector3f back = new Vector3f(a).sub(b);
        Vector3f on = new Vector3f(c).sub(b);
        Vector3f axis = new Vector3f(back).cross(on);
        if (axis.length() > 1.0E-3F * first * second) {
            float bent = back.angle(on);
            float wanted =
                    (float)
                            Math.acos(
                                    Math.clamp(
                                            (first * first + second * second - far * far)
                                                    / (2 * first * second),
                                            -1,
                                            1));
            axis.normalize();
            Quaternionf by =
                    new Quaternionf().rotationAxis(wanted - bent, axis.x, axis.y, axis.z);
            turn(lower, by);
            c.set(on).rotate(by).add(b);
        }
        turn(
                upper,
                new Quaternionf()
                        .rotationTo(new Vector3f(c).sub(a), new Vector3f(to).sub(a)));
        return new Vector3f(to).sub(spot(end));
    }
}
