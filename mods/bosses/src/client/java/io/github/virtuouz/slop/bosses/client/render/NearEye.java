package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Celophane's rings are wide enough to sweep past the players. They do no harm, but a bar of one
 * right before the eye would hide the fight, so none is drawn there.
 */
final class NearEye {
    /** No ring is drawn nearer to the eye than this, in blocks. */
    static final float NEAREST = 3.5F;

    private NearEye() {}

    static boolean orbits(String bone) {
        return bone.startsWith("ring") || bone.equals("doom_star");
    }

    /** The pose of an entity is measured from the camera, so the eye is where it begins. */
    static boolean tooClose(PoseStack pose, GeoCube cube) {
        pose.pushPose();
        RenderUtil.translateToPivotPoint(pose, cube);
        RenderUtil.rotateMatrixAroundCube(pose, cube);
        RenderUtil.translateAwayFromPivotPoint(pose, cube);
        Matrix4f at = pose.last().pose();
        boolean close = false;
        for (GeoQuad quad : cube.quads()) {
            if (quad == null) {
                continue;
            }
            for (int i = 0; i < quad.vertices().length && !close; i++) {
                Vector3f from = at.transformPosition(quad.vertices()[i].position(), new Vector3f());
                Vector3f to =
                        at.transformPosition(
                                quad.vertices()[(i + 1) % quad.vertices().length].position(),
                                new Vector3f());
                close = distance(from, to) < NEAREST;
            }
        }
        pose.popPose();
        return close;
    }

    /** How far the line from one point to the other passes from the origin. */
    static float distance(Vector3f from, Vector3f to) {
        Vector3f along = new Vector3f(to).sub(from);
        float length = along.lengthSquared();
        float share = length == 0 ? 0 : Math.clamp(-from.dot(along) / length, 0, 1);
        return along.mul(share).add(from).length();
    }
}
