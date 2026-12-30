package io.github.virtuouz.slop.combat.impl.clip;

import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The player's body from a clip's joints, only as far as the fists need it. Counts as the model
 * does: in pixels, x to the left, y down from the neck of someone standing, z back.
 */
final class Rig {
    /** The game draws players a little smaller than their model. */
    private static final double SIZE = 0.9375 / 16;

    private static final float ELBOW = 4;

    private Rig() {}

    /** A turn as the files count, in the model's axes: half a turn about x between them. */
    static Quaternionf turn(Quaterniond q) {
        return new Quaternionf((float) q.x, (float) -q.y, (float) -q.z, (float) q.w);
    }

    /**
     * The middle of a fist, in blocks from the feet, x to the left, y up, z forward.
     *
     * @param hips the place of the hips, as a clip has it
     * @param side -1 for the right hand, 1 for the left
     */
    static Vector3d fist(
            Vector3d hips,
            Quaterniond pelvis,
            Quaterniond chest,
            Quaterniond arm,
            Quaterniond elbow,
            int side) {
        return fist(hips, pelvis, chest, arm, elbow, side, null, 0);
    }

    /** The support bake also checks the socket against the straight arm. */
    static Vector3d fist(
            Vector3d hips,
            Quaterniond pelvis,
            Quaterniond chest,
            Quaterniond arm,
            Quaterniond elbow,
            int side,
            @Nullable Vector3d socket,
            double tick) {
        Vector3f origin =
                new Vector3f((float) hips.x * 16, 24 - (float) hips.y * 16, (float) -hips.z * 16);
        Quaternionf torso = turn(chest);
        Vector3f neck = Stance.neck(origin, torso, Stance.waist(turn(pelvis), torso));
        Vector3f shoulder = torso.transform(new Vector3f(side * 5, 2, 0)).add(neck);
        if (socket != null) {
            // One pixel beside the pivot line. Allow .02 px for packed joint rounding.
            double reach = Math.hypot(Skeleton.ARM, 1);
            Gltf.require(
                    shoulder.distance(Drawing.place(socket, false)) <= reach + .02,
                    (side < 0 ? "main" : "off") + " grip out of reach at " + tick);
        }
        Quaternionf fold = turn(elbow);
        float angle = (float) Math.IEEEremainder(2 * Math.atan2(fold.x, fold.w), 2 * Math.PI);
        Vector3f fist =
                Skeleton.fist(new Limb(shoulder, turn(arm), new Bend(angle, ELBOW, 0)), side);
        return new Vector3d(fist.x * SIZE, (24 - fist.y) * SIZE, -fist.z * SIZE);
    }
}
