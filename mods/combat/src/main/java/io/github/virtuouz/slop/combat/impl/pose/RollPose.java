package io.github.virtuouz.slop.combat.impl.pose;

import io.github.virtuouz.slop.combat.impl.RollCurve;
import java.util.ArrayList;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

/** The shape of a roll over its time, from 0 to 1. */
public final class RollPose {
    // The player model's pixels to blocks, and the height of the model's origin, as vanilla draws a
    // player.
    private static final float PIXEL = 0.9375F / 16;
    private static final float ORIGIN = 1.501F * 0.9375F;

    private RollPose() {}

    /** How far the body has tumbled, in degrees. It ends upright again. */
    public static double turn(double part) {
        // With the ground covered, so that it rolls rather than slides, and over before the end,
        // so that it lands on its feet.
        return 360 * RollCurve.covered(Math.min(1, part / 0.85));
    }

    /** How far the limbs are drawn in, 0 to 1. */
    public static double tuck(double part) {
        return smooth(Math.clamp(Math.min(part / 0.2, (1 - part) / 0.25), 0, 1));
    }

    /** How far the hands and the weapon go down in first person, 0 to 1. */
    public static double duck(double part) {
        // Without a jerk as it begins and ends.
        return smooth(Math.sin(Math.PI * Math.clamp(part, 0, 1)));
    }

    /** The parts of the player model. */
    public enum Part {
        HEAD(0, 0, 1.3F, 0, 4.5F, -7, box(-4, -8, -4, 4, 0, 4)),
        BODY(0, 0, 0.9F, 0, 4.5F, -7, box(-4, 0, -2, 4, 12, 2)),
        RIGHT_ARM(-5, 2, -1.1F, -0.25F, 6.5F, -6, box(-3, -2, -2, 1, 10, 2)),
        LEFT_ARM(5, 2, -1.1F, 0.25F, 6.5F, -6, box(-1, -2, -2, 3, 10, 2)),
        RIGHT_LEG(-1.9F, 12, -2.0F, 0.12F, 12, 2, box(-2, 0, -2, 2, 12, 2)),
        LEFT_LEG(1.9F, 12, -1.85F, -0.12F, 12, 2, box(-2, 0, -2, 2, 12, 2));

        private final Limb standing;
        private final Limb tucked;
        // The same with elbows and knees.
        private Limb bent;
        private final float[] box;

        Part(float x, float y, float xRot, float zRot, float tuckY, float tuckZ, float[] box) {
            this.standing = new Limb(x, y, 0, 0, 0, Bend.NONE);
            this.tucked = new Limb(x, tuckY, tuckZ, xRot, zRot, Bend.NONE);
            this.bent = tucked;
            this.box = box;
        }

        static {
            RIGHT_ARM.bent = new Limb(-5, 6.5F, -6, 0.25F, -0.1F, new Bend(-1.35F, 4, 0));
            LEFT_ARM.bent = new Limb(5, 6.5F, -6, 0.25F, 0.1F, new Bend(-1.35F, 4, 0));
            RIGHT_LEG.bent = new Limb(-1.9F, 12, 2, -2.2F, 0.12F, new Bend(2.2F, 6, 0));
            LEFT_LEG.bent = new Limb(1.9F, 12, 2, -2.05F, -0.12F, new Bend(2.2F, 6, 0));
        }

        private static float[] box(float... corners) {
            return corners;
        }
    }

    /** Where a part hangs and how it is turned, as the player model counts. */
    public record Limb(float x, float y, float z, float xRot, float zRot, Bend bend) {}

    /**
     * @param bends whether elbows and knees bend, which takes drawn animations
     */
    public static Limb limb(Part part, double tuck, boolean bends) {
        Limb a = part.standing;
        Limb b = bends ? part.bent : part.tucked;
        float t = (float) tuck;
        return new Limb(
                a.x + (b.x - a.x) * t,
                a.y + (b.y - a.y) * t,
                a.z + (b.z - a.z) * t,
                b.xRot * t,
                b.zRot * t,
                b.bend.times(t));
    }

    /** The corners of the body as tucked, in blocks above the feet. The player faces toward -z. */
    public static List<Vector3f> corners(double tuck, boolean bends) {
        List<Vector3f> corners = new ArrayList<>();
        for (Part part : Part.values()) {
            Limb limb = limb(part, tuck, bends);
            Quaternionf turned = new Quaternionf().rotationZYX(limb.zRot, 0, limb.xRot);
            for (int i = 0; i < 8; i++) {
                Vector3f corner =
                        limb.bend
                                .move(
                                        new Vector3f(
                                                part.box[(i & 1) == 0 ? 0 : 3],
                                                part.box[(i & 2) == 0 ? 1 : 4],
                                                part.box[(i & 4) == 0 ? 2 : 5]))
                                .rotate(turned)
                                .add(limb.x, limb.y, limb.z)
                                .mul(-PIXEL, -PIXEL, PIXEL);
                corners.add(corner.add(0, ORIGIN, 0));
            }
        }
        return corners;
    }

    /** The middle of the tucked body, around which it tumbles. */
    public static Vector3f middle(List<Vector3f> corners) {
        Vector3f low = new Vector3f(corners.getFirst());
        Vector3f high = new Vector3f(low);
        for (Vector3f corner : corners) {
            low.min(corner);
            high.max(corner);
        }
        return low.add(high).mul(0.5F);
    }

    /** How high the middle must be so that the body, turned around it, rests on the ground. */
    public static float height(List<Vector3f> corners, Vector3f middle, Quaternionfc turn) {
        float lowest = Float.MAX_VALUE;
        for (Vector3f corner : corners) {
            lowest = Math.min(lowest, new Vector3f(corner).sub(middle).rotate(turn).y);
        }
        return -lowest;
    }

    private static double smooth(double p) {
        return p * p * (3 - 2 * p);
    }
}
