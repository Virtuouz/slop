package io.github.virtuouz.slop.bosses.giant;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How the giant holds herself, as plain numbers, so that one stance can turn into another. Places
 * are in blocks from the middle of the island, at its ground: x to the east, z to the south, where
 * she stands looking north. Her right hand is the eastern one.
 */
public final class GiantStance {
    // Of her whole body: how far up, bent forward, turned to her left, leaned to the east.
    static final int RISE = 0;
    static final int LEAN = 1;
    static final int TWIST = 2;
    static final int SIDE = 3;
    // Of her head: bowed, turned, tilted. Eyes shut from 0 to 1.
    static final int LOOK = 4;
    static final int TURN = 5;
    static final int TILT = 6;
    static final int LIDS = 7;
    // How far her rays spread, how bright she is, how much she breathes, how much is gone.
    static final int RAYS = 8;
    static final int LIGHT = 9;
    static final int LIFE = 10;
    static final int GONE = 11;
    // How far she has drawn back from the island.
    static final int AWAY = 12;
    // Of each arm: the wrist, the way the hand is turned, where the elbow goes, how far it is shut:
    // 0 flat, 1 at ease, 2 a fist.
    private static final int ARMS = 13;
    static final int WRIST = 0;
    static final int HAND = 3;
    static final int ELBOW = 7;
    static final int CURL = 10;
    private static final int ARM = 11;

    /** How many numbers it is. */
    public static final int SIZE = ARMS + 2 * ARM;

    final float[] v;

    GiantStance(float[] values) {
        v = values;
    }

    /** The place of a number of an arm. 0 is her right one, in the east, 1 her left one. */
    static int arm(int arm, int what) {
        return ARMS + arm * ARM + what;
    }

    /** At rest: her face high over the rim, and an arm on either side of the island. */
    static GiantStance idle() {
        GiantStance s = new GiantStance(new float[SIZE]);
        s.v[RAYS] = 1;
        s.v[LIGHT] = 1;
        s.v[LIFE] = 1;
        return s.body(4, 0, 0).head(22, 0, 0).idleArm(0).idleArm(1);
    }

    /**
     * At rest once the sides are gone: her fingers lie on what is left, within everybody's reach.
     */
    static GiantStance narrow() {
        GiantStance s = idle();
        for (int arm = 0; arm < 2; arm++) {
            s.hand(arm, arm == 0 ? 66 : 65, arm == 0 ? 19 : 16, arm == 0 ? 46 : 44, 0.42F)
                    .points(arm, -0.9F, -0.17F, -0.5F, -0.1F, -1, 0.1F)
                    .elbow(arm, 1, -0.2F, 0);
        }
        return s.body(9, 0, 0).head(25, 0, 0);
    }

    GiantStance idleArm(int arm) {
        return hand(arm, arm == 0 ? 86 : 92, 22, arm == 0 ? 64 : 53, 0.52F)
                .points(arm, -0.25F, -0.08F, -1, -0.1F, -1, 0.15F)
                .elbow(arm, 1, -0.31F, 0);
    }

    GiantStance copy() {
        return new GiantStance(v.clone());
    }

    GiantStance set(int what, float value) {
        v[what] = value;
        return this;
    }

    GiantStance body(float lean, float twist, float side) {
        return set(LEAN, lean).set(TWIST, twist).set(SIDE, side);
    }

    GiantStance head(float look, float turn, float tilt) {
        return set(LOOK, look).set(TURN, turn).set(TILT, tilt);
    }

    // All that follows is given as for the right arm, and mirrored for the left one.

    GiantStance hand(int arm, float x, float y, float z, float curl) {
        int at = arm(arm, WRIST);
        v[at] = arm == 0 ? x : -x;
        v[at + 1] = y;
        v[at + 2] = z;
        return set(arm(arm, CURL), curl);
    }

    /** Which way the fingers point, and which way the palm looks. */
    GiantStance points(int arm, float fx, float fy, float fz, float px, float py, float pz) {
        float s = arm == 0 ? 1 : -1;
        Vector3f y = new Vector3f(-fx * s, -fy, -fz).normalize();
        Vector3f x = y.cross(new Vector3f(-px * s, -py, -pz), new Vector3f()).normalize();
        Vector3f z = x.cross(y, new Vector3f());
        Quaternionf q = new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
        int at = arm(arm, HAND);
        v[at] = q.x;
        v[at + 1] = q.y;
        v[at + 2] = q.z;
        v[at + 3] = q.w;
        return this;
    }

    GiantStance elbow(int arm, float x, float y, float z) {
        int at = arm(arm, ELBOW);
        v[at] = arm == 0 ? x : -x;
        v[at + 1] = y;
        v[at + 2] = z;
        return this;
    }

    /** A turn and its opposite are the same: takes the one nearer to that of another stance. */
    void nearTo(GiantStance other) {
        for (int arm = 0; arm < 2; arm++) {
            int at = arm(arm, HAND);
            float dot = 0;
            for (int i = 0; i < 4; i++) {
                dot += v[at + i] * other.v[at + i];
            }
            if (dot < 0) {
                for (int i = 0; i < 4; i++) {
                    v[at + i] = -v[at + i];
                }
            }
        }
    }

    Vector3f wrist(int arm) {
        int at = arm(arm, WRIST);
        return new Vector3f(v[at], v[at + 1], v[at + 2]);
    }

    Vector3f elbow(int arm) {
        int at = arm(arm, ELBOW);
        return new Vector3f(v[at], v[at + 1], v[at + 2]);
    }

    Quaternionf turned(int arm) {
        int at = arm(arm, HAND);
        return new Quaternionf(v[at], v[at + 1], v[at + 2], v[at + 3]).normalize();
    }

    public float curl(int arm) {
        return v[arm(arm, CURL)];
    }

    /** How far her whole body is above its place, or below it before she has risen. */
    public float rise() {
        return v[RISE];
    }

    public float lean() {
        return v[LEAN];
    }

    public float twist() {
        return v[TWIST];
    }

    public float turn() {
        return v[TURN];
    }

    public float look() {
        return v[LOOK];
    }

    public float tilt() {
        return v[TILT];
    }

    public float lids() {
        return Math.clamp(v[LIDS], 0, 1);
    }

    public float rays() {
        return v[RAYS];
    }

    public float light() {
        return v[LIGHT];
    }

    public float gone() {
        return Math.clamp(v[GONE], 0, 1);
    }
}
