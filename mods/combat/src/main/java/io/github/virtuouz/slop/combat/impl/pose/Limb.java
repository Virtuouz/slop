package io.github.virtuouz.slop.combat.impl.pose;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * An arm or leg that reaches for a place: how it is turned at its pivot and how far it bends.
 *
 * @param at where its pivot is, in the model's pixels
 */
public record Limb(Vector3f at, Quaternionf turn, Bend bend) {
    private static final float MOST = 2.6F;

    /**
     * @param root the shoulder or hip
     * @param target where its end should be. If that is too far, it points there
     * @param length how long the limb is, from its pivot to the middle of the hand or the sole
     * @param joint how far down the elbow or knee is
     * @param forward whether it folds forward, as an elbow does, or back, as a knee does
     * @param pole where the elbow or knee points
     * @param aside how far the limb's middle is off its pivot, to the model's x
     */
    public static Limb reach(
            Vector3f root,
            Vector3f target,
            float length,
            float joint,
            boolean forward,
            Vector3f pole,
            float aside) {
        float sign = forward ? -1 : 1;
        Vector3f goal = new Vector3f(target);
        Quaternionf turn = new Quaternionf();
        Bend bend = Bend.NONE;
        // The box hangs beside its pivot, by a little that depends on how it is turned.
        for (int i = 0; i < 5; i++) {
            Vector3f to = new Vector3f(goal).sub(root);
            bend = new Bend(sign * fold(to.length(), length, joint), joint, 0);
            Vector3f end = bend.move(new Vector3f(0, length, 0));
            Matrix3f local = frame(end, new Vector3f(0, 0, -sign));
            Matrix3f world = frame(to, pole);
            turn = new Quaternionf().setFromNormalized(world.mul(local.transpose()));
            goal.set(target).sub(turn.transform(new Vector3f(aside, 0, 0)));
        }
        return new Limb(new Vector3f(root), turn, bend);
    }

    /**
     * The three angles by which the game's models turn a part, x first. The library's own way back
     * from a rotation is only right for small angles.
     */
    public static Vector3f angles(Quaternionf turn) {
        Matrix3f m = new Matrix3f().set(turn);
        float side = (float) Math.asin(Math.clamp(-m.m02, -1.0F, 1.0F));
        if (Math.abs(m.m02) > 0.99999F) {
            // Turned exactly sideways, the other two turn around the same line: one does it all.
            return new Vector3f(0, side, (float) Math.atan2(-m.m10, m.m11));
        }
        return new Vector3f(
                (float) Math.atan2(m.m12, m.m22), side, (float) Math.atan2(m.m01, m.m00));
    }

    /** Where a point of the straight limb is. */
    public Vector3f point(Vector3f p) {
        return turn.transform(bend.move(p)).add(at);
    }

    /** How the limb's end is turned. */
    public Quaternionf end() {
        return new Quaternionf(turn).rotateX(bend.angle()).rotateY(bend.twist());
    }

    /** How far it must bend for its end to be {@code reach} away. */
    private static float fold(float reach, float length, float joint) {
        float low = 0.02F;
        float high = MOST;
        for (int i = 0; i < 14; i++) {
            float middle = (low + high) / 2;
            float far = new Bend(middle, joint, 0).move(new Vector3f(0, length, 0)).length();
            if (far > reach) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return (low + high) / 2;
    }

    private static Matrix3f frame(Vector3f along, Vector3f toward) {
        Vector3f a = new Vector3f(along);
        if (a.lengthSquared() < 1.0E-6F) {
            a.set(0, 1, 0);
        }
        a.normalize();
        Vector3f b = new Vector3f(toward).sub(new Vector3f(a).mul(toward.dot(a)));
        if (b.lengthSquared() < 1.0E-6F) {
            // It points straight at its elbow: any other side does.
            b.set(a.y, a.z, a.x).sub(new Vector3f(a).mul(b.dot(a)));
        }
        b.normalize();
        return new Matrix3f(a, b, new Vector3f(a).cross(b));
    }
}
