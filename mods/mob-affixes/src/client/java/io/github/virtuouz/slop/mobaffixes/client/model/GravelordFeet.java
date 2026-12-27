package io.github.virtuouz.slop.mobaffixes.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Collection;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Stopping halfway through a stride blends joint angles. A straightening knee can put the foot
 * below both of its endpoints. Move the whole limb up by just that much during the blend.
 */
final class GravelordFeet {
    private GravelordFeet() {}

    static void settle(Collection<GeoBone> bones) {
        PoseStack stack = new PoseStack();
        for (GeoBone bone : bones) {
            String name = bone.getName();
            if (name.startsWith("leg_")
                    || name.startsWith("arm_")
                    || (name.startsWith("seg_")
                            && (name.contains("_arm_") || name.contains("_leg_"))
                            && !name.endsWith("_lower"))) {
                stack.pushPose();
                parent(stack, bone);
                float y = bottom(stack, bone);
                if (y < 0) {
                    // Inverse rotation of straight up, in pixels. GeckoLib mirrors position X.
                    Matrix4f m = stack.last().pose();
                    float lift = -16 * y;
                    bone.updatePosition(
                            bone.getPosX() - lift * m.m01(),
                            bone.getPosY() + lift * m.m11(),
                            bone.getPosZ() + lift * m.m21());
                }
                stack.popPose();
            }
        }
    }

    private static void parent(PoseStack stack, GeoBone bone) {
        GeoBone up = bone.getParent();
        // The game places each husk's segment on its own patch of ground.
        if (up != null && !bone.getName().startsWith("husk_")) {
            parent(stack, up);
            RenderUtil.prepMatrixForBone(stack, up);
        }
    }

    private static float bottom(PoseStack stack, GeoBone bone) {
        stack.pushPose();
        RenderUtil.prepMatrixForBone(stack, bone);
        float y = 0;
        for (GeoCube cube : bone.getCubes()) {
            stack.pushPose();
            RenderUtil.translateToPivotPoint(stack, cube);
            RenderUtil.rotateMatrixAroundCube(stack, cube);
            RenderUtil.translateAwayFromPivotPoint(stack, cube);
            Matrix4f m = stack.last().pose();
            for (GeoQuad quad : cube.quads()) {
                if (quad == null) continue;
                for (GeoVertex vertex : quad.vertices()) {
                    Vector3f p = vertex.position();
                    y = Math.min(y, m.m01() * p.x + m.m11() * p.y + m.m21() * p.z + m.m31());
                }
            }
            stack.popPose();
        }
        for (GeoBone child : bone.getChildBones()) {
            String name = child.getName();
            if (name.startsWith("forearm_")
                    || name.startsWith("palm_")
                    || name.startsWith("shin_")
                    || name.endsWith("_lower")) {
                y = Math.min(y, bottom(stack, child));
            }
        }
        stack.popPose();
        return y;
    }
}
