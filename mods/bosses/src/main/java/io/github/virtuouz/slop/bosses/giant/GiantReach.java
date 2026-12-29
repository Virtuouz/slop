package io.github.virtuouz.slop.bosses.giant;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** What of her a player can touch: lengths of arm and hand, as thick as they look. */
public final class GiantReach {
    private static final float FORE_THICK = 9;
    private static final float FIST_THICK = 15;
    private static final float HAND_THICK = 9;

    /** From the middle of her hand to its edges, thumb aside. */
    private static final float HAND_HALF = 13;

    // Her arm is as deadly where it stops a little above the ground.
    private static final double ABOVE = 7;
    private static final float FINGERS_THICK = 5;

    private GiantReach() {}

    /** From one place to another, rounded, this thick on each side. */
    public record Length(String name, Vector3f from, Vector3f to, float thick) {
        /** Whether a box, relative to the island's middle, reaches into it by more than this. */
        public boolean touches(AABB box, double by) {
            Vec3 middle = box.getCenter();
            Vec3 on = nearest(middle);
            double x = on.x - Math.clamp(on.x, box.minX, box.maxX);
            double y = on.y - Math.clamp(on.y, box.minY, box.maxY);
            double z = on.z - Math.clamp(on.z, box.minZ, box.maxZ);
            double thin = thick - by;
            return thin > 0 && x * x + y * y + z * z < thin * thin;
        }

        /** The place on its middle line that is nearest to this one as seen from above. */
        Vec3 over(Vec3 to) {
            Vec3 a = new Vec3(from);
            Vec3 way = new Vec3(this.to).subtract(a);
            Vec3 flat = way.multiply(1, 0, 1);
            double along = to.subtract(a).dot(flat) / Math.max(1e-6, flat.lengthSqr());
            return a.add(way.scale(Math.clamp(along, 0, 1)));
        }

        /** The place on its middle line nearest to this one. */
        public Vec3 nearest(Vec3 to) {
            Vec3 a = new Vec3(from);
            Vec3 way = new Vec3(this.to).subtract(a);
            double along = to.subtract(a).dot(way) / Math.max(1e-6, way.lengthSqr());
            return a.add(way.scale(Math.clamp(along, 0, 1)));
        }
    }

    /** Forearm and hand of one arm. */
    public static List<Length> arm(GiantBody body, int arm) {
        String side = arm == 0 ? "right" : "left";
        List<Length> lengths = new ArrayList<>(3);
        lengths.add(new Length("fore_" + side, body.elbow[arm], body.wrist[arm], FORE_THICK));
        if (body.fist(arm) > 0.5F) {
            lengths.add(
                    new Length(
                            "hand_" + side,
                            body.onHand(arm, 0, 6, 9),
                            body.onHand(arm, 0, 22, 9),
                            FIST_THICK));
        } else {
            Vector3f knuckles = body.onHand(arm, 0, GiantBody.PALM, 0);
            lengths.add(
                    new Length("hand_" + side, body.onHand(arm, 0, 6, 0), knuckles, HAND_THICK));
            lengths.add(new Length("fingers_" + side, knuckles, tips(body, arm), HAND_THICK - 1));
        }
        return lengths;
    }

    /** The tips of the fingers, which come toward the palm the more they curl. */
    private static Vector3f tips(GiantBody body, int arm) {
        float curl = Math.clamp(body.stance.curl(arm), 0, 1);
        return body.onHand(arm, 0, GiantBody.REACH - 14 * curl, 2 + 18 * curl);
    }

    // Of the shut hand, from the wrist: its middle and half its size, thumb, fingers and palm.
    private static final Vector3f FIST_AT = new Vector3f(0, -15, -9.5F);
    private static final Vector3f FIST_HALF = new Vector3f(13.5F, 17, 18.5F);

    /** Whether a box reaches into her arm or hand by more than this. */
    public static boolean inside(GiantBody body, int arm, AABB box, double by) {
        for (Length length : arm(body, arm)) {
            boolean fist = length.thick() == FIST_THICK;
            if (fist ? inFist(body, arm, box, by) : length.touches(box, by)) {
                return true;
            }
        }
        return false;
    }

    /** A fist is a block and not round, as its shape is seen from a few steps away. */
    private static boolean inFist(GiantBody body, int arm, AABB box, double by) {
        Vector3f at = box.getCenter().toVector3f().sub(body.wrist[arm]);
        body.hand[arm].transformInverse(at).sub(FIST_AT);
        for (int i = 0; i < 3; i++) {
            // How far the box reaches along this side of the fist.
            Vector3f side = new Vector3f().setComponent(i, 1);
            body.hand[arm].transform(side);
            double reach =
                    (Math.abs(side.x) * box.getXsize()
                                    + Math.abs(side.y) * box.getYsize()
                                    + Math.abs(side.z) * box.getZsize())
                            / 2;
            if (Math.abs(at.get(i)) > FIST_HALF.get(i) + reach - by) {
                return false;
            }
        }
        return true;
    }

    /** Whether a blow of the arm comes down on a box: it stands under it, or all but. */
    public static boolean crushes(List<Length> arm, AABB box) {
        for (Length length : arm) {
            Vec3 on = length.over(box.getCenter());
            double across = on.subtract(box.getCenter()).horizontalDistance() - box.getXsize() / 2;
            if (across < length.thick() * 0.95
                    && on.y - length.thick() < box.maxY + ABOVE
                    && on.y + length.thick() > box.minY) {
                return true;
            }
        }
        return false;
    }

    /** Whether the shock of the blow reaches a box that stands on the ground. */
    public static boolean shakes(List<Length> arm, AABB box, double reach) {
        for (Length length : arm) {
            Vec3 on = length.over(box.getCenter());
            double across = on.subtract(box.getCenter()).horizontalDistance();
            if (across < length.thick() + reach && on.y - length.thick() < box.maxY + ABOVE) {
                return true;
            }
        }
        return false;
    }

    /** Whether the open hand touches a box: as broad as it is, and as thin. */
    public static boolean rakes(GiantBody body, int arm, AABB box) {
        Vector3f at = box.getCenter().toVector3f().sub(body.wrist[arm]);
        body.hand[arm].transformInverse(at);
        double wide = box.getXsize() / 2;
        if (Math.abs(at.x) > HAND_HALF + wide) {
            return false;
        }
        // Seen from its edge, the hand is two lines: to the knuckles, and on to the tips.
        Vector3f knuckles = new Vector3f(0, -GiantBody.PALM, 0);
        Vector3f tips = tips(body, arm).sub(body.wrist[arm]);
        body.hand[arm].transformInverse(tips);
        double reach = FINGERS_THICK + Math.max(wide, box.getYsize() / 2);
        return away(at, new Vector3f(), knuckles) < reach || away(at, knuckles, tips) < reach;
    }

    private static double away(Vector3f at, Vector3f from, Vector3f to) {
        double wy = to.y - from.y;
        double wz = to.z - from.z;
        double along = ((at.y - from.y) * wy + (at.z - from.z) * wz) / (wy * wy + wz * wz);
        along = Math.clamp(along, 0, 1);
        return Math.hypot(at.y - from.y - wy * along, at.z - from.z - wz * along);
    }
}
