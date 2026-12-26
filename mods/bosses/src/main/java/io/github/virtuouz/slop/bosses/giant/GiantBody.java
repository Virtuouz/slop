package io.github.virtuouz.slop.bosses.giant;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where her body is in a stance. The server asks it what her arms reach, and a player's game draws
 * her by it, so that both mean the same place. In blocks from the middle of the island. The lengths
 * are those of {@code art/scripts/celophane_giant.mjs}, where a pixel is a block.
 */
public final class GiantBody {
    /** Where the ground of the island's middle is in her model, and how far away she stands. */
    public static final float GROUND = 442;

    public static final float AWAY = 190;
    public static final float UPPER = 93;
    public static final float FORE = 114;

    /** From the wrist to the knuckles, and to the tips of the flat fingers. */
    public static final float PALM = 28;

    public static final float REACH = 60;

    private static final float BEND = 324;
    private static final Vector3f CHEST = new Vector3f(0.6F, 381, -2.7F);
    private static final Vector3f SHOULDER = new Vector3f(54, 459, 0);
    // Shoulders go along with the hands by this much.
    private static final float SHRUG = 6;

    public final GiantStance stance;
    public final Matrix4f body;
    public final Matrix4f chest;
    public final Vector3f[] shoulder = new Vector3f[2];
    public final Vector3f[] elbow = new Vector3f[2];
    public final Vector3f[] wrist = new Vector3f[2];
    public final Quaternionf[] upper = new Quaternionf[2];
    public final Quaternionf[] fore = new Quaternionf[2];
    public final Quaternionf[] hand = new Quaternionf[2];

    public GiantBody(GiantStance stance) {
        this.stance = stance;
        float[] v = stance.v;
        float lean = (float) Math.toRadians(v[GiantStance.LEAN]);
        body =
                new Matrix4f()
                        .translation(0, v[GiantStance.RISE] - GROUND, AWAY)
                        .translate(0, BEND, 0)
                        .rotateX(-lean * 0.6F)
                        .rotateZ((float) Math.toRadians(-v[GiantStance.SIDE] * 0.6F))
                        .translate(0, -BEND, 0);
        chest =
                new Matrix4f(body)
                        .translate(CHEST)
                        .rotateY((float) Math.toRadians(v[GiantStance.TWIST]))
                        .rotateX(-lean * 0.4F)
                        .rotateZ((float) Math.toRadians(-v[GiantStance.SIDE] * 0.4F))
                        .translate(-CHEST.x, -CHEST.y, -CHEST.z);
        for (int arm = 0; arm < 2; arm++) {
            reach(arm);
        }
    }

    /** Two lengths of arm from the shoulder to where the hand has to be. */
    private void reach(int arm) {
        Vector3f from =
                chest.transformPosition(
                        new Vector3f(arm == 0 ? SHOULDER.x : -SHOULDER.x, SHOULDER.y, SHOULDER.z));
        Vector3f to = stance.wrist(arm);
        Vector3f way = to.sub(from, new Vector3f());
        from.add(way.normalize(SHRUG, new Vector3f()));
        to.sub(from, way);
        float far = way.length();
        way.div(far);
        // What is out of reach she reaches for with a straight arm, and never quite straight.
        float most = (UPPER + FORE) * 0.997F;
        float least = FORE - UPPER + 12;
        float length = Math.clamp(far, least, most);
        to = way.mul(length, new Vector3f()).add(from);
        Vector3f out = stance.elbow(arm);
        out.sub(way.mul(out.dot(way), new Vector3f()));
        if (out.lengthSquared() < 1e-6F) {
            out.set(0, 1, 0).sub(way.mul(way.y, new Vector3f()));
        }
        out.normalize();
        float along = (UPPER * UPPER - FORE * FORE + length * length) / (2 * length);
        float aside = (float) Math.sqrt(Math.max(0, UPPER * UPPER - along * along));
        shoulder[arm] = from;
        elbow[arm] = way.mul(along, new Vector3f()).add(out.mul(aside, new Vector3f())).add(from);
        wrist[arm] = to;
        hand[arm] = stance.turned(arm);
        Vector3f thumb = hand[arm].transform(new Vector3f(1, 0, 0));
        Vector3f back = hand[arm].transform(new Vector3f(0, 0, 1));
        fore[arm] = along(elbow[arm], to, thumb, back);
        upper[arm] = along(from, elbow[arm], thumb, back);
    }

    /** A length of arm that hangs down in the model, turned like the hand as far as it can be. */
    private static Quaternionf along(Vector3f from, Vector3f to, Vector3f thumb, Vector3f back) {
        Vector3f y = from.sub(to, new Vector3f()).normalize();
        // Of the hand's two sides, whichever lies less along the arm, both weighed.
        Vector3f x = new Vector3f(thumb).sub(y.mul(thumb.dot(y), new Vector3f()));
        Vector3f other = y.cross(new Vector3f(back), new Vector3f());
        x.add(other);
        if (x.lengthSquared() < 1e-6F) {
            x.set(1, 0, 0).sub(y.mul(y.x, new Vector3f()));
        }
        x.normalize();
        return new Quaternionf().setFromNormalized(new Matrix3f(x, y, x.cross(y, new Vector3f())));
    }

    /** A place on the hand: toward the thumb, along the fingers and out of the palm. */
    public Vector3f onHand(int arm, float thumb, float along, float palm) {
        return hand[arm]
                .transform(new Vector3f(arm == 0 ? thumb : -thumb, -along, -palm))
                .add(wrist[arm]);
    }

    /** How far the hand is shut, from 0 at ease to 1. */
    public float fist(int arm) {
        return Math.clamp(stance.curl(arm) - 1, 0, 1);
    }
}
