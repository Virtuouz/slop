package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Vector3f;

/** The white glint of a perfect block: a star of light on the blade that shrinks away. */
final class Flash {
    private Flash() {}

    /** A tumble can leave both weapons in their ordinary item transforms. */
    static void held(
            PoseStack stack, MultiBufferSource buffers, ItemGrip item, float size, double flash) {
        Vector3f at = new Vector3f(item.blade()).mul(item.length() * .6F).add(item.grip());
        draw(stack, buffers, at, size, (float) flash);
    }

    static void draw(
            PoseStack poseStack, MultiBufferSource buffers, Vector3f at, float size, float bright) {
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        float length = size * (0.5F + bright * 0.5F);
        float width = length * 0.09F;
        // In each of the three planes, so that it shows from everywhere.
        for (int plane = 0; plane < 3; plane++) {
            for (int ray = 0; ray < 4; ray++) {
                Vector3f out1 = corner(plane, ray < 2 ? length : 0, ray < 2 ? 0 : length);
                Vector3f side = corner(plane, ray < 2 ? 0 : width, ray < 2 ? width : 0);
                if (ray % 2 == 1) {
                    out1.negate();
                }
                Vector3f tip = out1.add(at);
                Vector3f a = new Vector3f(at).add(side);
                Vector3f b = new Vector3f(at).sub(side);
                // Both windings: only one of them faces the viewer.
                point(poseStack, out, a, bright);
                point(poseStack, out, tip, 0);
                point(poseStack, out, b, bright);
                point(poseStack, out, at, bright);
                point(poseStack, out, at, bright);
                point(poseStack, out, b, bright);
                point(poseStack, out, tip, 0);
                point(poseStack, out, a, bright);
            }
        }
    }

    private static Vector3f corner(int plane, float u, float v) {
        return switch (plane) {
            case 0 -> new Vector3f(u, v, 0);
            case 1 -> new Vector3f(0, u, v);
            default -> new Vector3f(v, 0, u);
        };
    }

    private static void point(PoseStack poseStack, VertexConsumer out, Vector3f at, float alpha) {
        out.addVertex(poseStack.last().pose(), at.x, at.y, at.z)
                .setColor(1.0F, 0.97F, 0.85F, alpha);
    }
}
