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
    private static final float LEAST = 0.02F;
    private static final float MOST = 2.6F;
    // Nobody sees anything smaller than this, in pixels.
    private static final float SETTLED = 1.0E-3F;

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
            Vector3f next = turn.transform(new Vector3f(-aside, 0, 0)).add(target);
            if (next.distanceSquared(goal) < SETTLED * SETTLED) {
                break;
            }
            goal.set(next);
        }
        return new Limb(new Vector3f(root), turn, bend);
    }

    /**
     * A limb whose lower part points as given, however far that lets its end get.
     *
     * @param target where its end should be
     * @param lower where the part below the joint points
     * @param pole where the elbow or knee points while the limb is straight
     */
    static Limb pointing(
            Vector3f root,
            Vector3f target,
            float length,
            float joint,
            boolean forward,
            Vector3f lower,
            Vector3f pole,
            float aside) {
        float sign = forward ? -1 : 1;
        Vector3f goal = new Vector3f(target).sub(root);
        Vector3f upper = new Vector3f(goal).fma(joint - length, lower);
        Limb limb = null;
        // The joint is round, and the box hangs beside its pivot: both move the end by a little.
        for (int i = 0; i < 3; i++) {
            Vector3f along = new Vector3f(upper).normalize();
            Vector3f back = new Vector3f(lower).negate().fma(0.05F, pole);
            Matrix3f local = frame(new Vector3f(0, 1, 0), new Vector3f(0, 0, -sign));
            Quaternionf turn =
                    new Quaternionf()
                            .setFromNormalized(frame(along, back).mul(local.transpose()));
            float angle = Math.clamp(along.angle(lower), LEAST, MOST);
            limb = new Limb(new Vector3f(root), turn, new Bend(sign * angle, joint, 0));
            Vector3f off = new Vector3f(along).mul(joint).fma(length - joint, lower).add(root);
            off.sub(limb.point(new Vector3f(aside, length, 0)));
            upper.set(goal).fma(joint - length, lower).add(off);
        }
        return limb;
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
        // The further it bends, the nearer the end comes. A line between the two sides of the
        // answer tells where it about is.
        float low = LEAST;
        float high = MOST;
        float over = away(low, length, joint) - reach;
        float under = away(high, length, joint) - reach;
        if (over <= 0) {
            return low;
        }
        if (under >= 0) {
            return high;
        }
        float angle = low;
        int side = 0;
        for (int i = 0; i < 14; i++) {
            angle = (low * under - high * over) / (under - over);
            float off = away(angle, length, joint) - reach;
            if (Math.abs(off) < SETTLED / 4) {
                break;
            }
            // The end that stays twice counts half, or it would never come nearer.
            if (off > 0) {
                low = angle;
                over = off;
                under = side > 0 ? under / 2 : under;
                side = 1;
            } else {
                high = angle;
                under = off;
                over = side < 0 ? over / 2 : over;
                side = -1;
            }
        }
        return angle;
    }

    private static float away(float angle, float length, float joint) {
        return new Bend(angle, joint, 0).move(new Vector3f(0, length, 0)).length();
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
