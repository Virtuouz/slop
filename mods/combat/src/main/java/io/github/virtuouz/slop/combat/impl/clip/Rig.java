package io.github.virtuouz.slop.combat.impl.clip;

import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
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

    private static final float WAIST = 8;
    private static final float ELBOW = 4;

    private Rig() {}

    /** A turn as the files count, in the model's axes: half a turn about x between them. */
    private static Quaternionf turn(Quaterniond q) {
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
        Vector3f origin =
                new Vector3f((float) hips.x * 16, 24 - (float) hips.y * 16, (float) -hips.z * 16);
        Quaternionf torso = turn(chest);
        // The waist bends so that the hips stay as they are under the turned chest.
        Quaternionf lower = new Quaternionf(torso).conjugate().mul(turn(pelvis));
        Vector3f down = lower.transform(new Vector3f(0, 1, 0));
        float bend = (float) Math.atan2(down.z, down.y);
        Vector3f right = lower.transform(new Vector3f(1, 0, 0)).rotateX(-bend);
        Bend waist = new Bend(bend, WAIST, (float) Math.atan2(-right.z, right.x));
        Vector3f neck = origin.sub(torso.transform(waist.move(new Vector3f(0, 12, 0))));
        Vector3f shoulder = torso.transform(new Vector3f(side * 5, 2, 0)).add(neck);
        Quaternionf fold = turn(elbow);
        float angle = (float) Math.IEEEremainder(2 * Math.atan2(fold.x, fold.w), 2 * Math.PI);
        Vector3f fist =
                Skeleton.fist(new Limb(shoulder, turn(arm), new Bend(angle, ELBOW, 0)), side);
        return new Vector3d(fist.x * SIZE, (24 - fist.y) * SIZE, -fist.z * SIZE);
    }
}
