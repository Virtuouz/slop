package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws a part of a model bent, with the texture it has: skin, second layer and armor alike. */
public final class Bending {
    // The bend is drawn as this many straight pieces.
    private static final int PIECES = 5;

    private static final float EPSILON = 1.0E-3F;

    private Bending() {}

    /** What every {@link ModelPart} becomes, unless another mod is in the way. */
    public interface Part {
        Bend slop_combat$bend();

        void slop_combat$bend(Bend bend);
    }

    public static Bend of(ModelPart part) {
        return (Object) part instanceof Part bent ? bent.slop_combat$bend() : Bend.NONE;
    }

    public static void set(ModelPart part, Bend bend) {
        if ((Object) part instanceof Part bent) {
            bent.slop_combat$bend(bend);
        }
    }

    /** Goes to the far end of a bent part, for what hangs there, such as an item in the hand. */
    public static void follow(ModelPart part, PoseStack poseStack) {
        Bend bend = of(part);
        if (bend.straight()) {
            return;
        }
        float end = bend.joint() + Bend.HALF;
        Vector3f at = bend.move(new Vector3f(0, end, 0));
        poseStack.translate(at.x / 16, at.y / 16, at.z / 16);
        poseStack.mulPose(new Quaternionf().rotationX(bend.angle()).rotateY(bend.twist()));
        poseStack.translate(0, -end / 16, 0);
    }

    /** Draws one box's sides, cut into pieces around the joint. */
    public static void draw(
            ModelPart.Polygon[] sides,
            Bend bend,
            PoseStack.Pose pose,
            VertexConsumer out,
            int light,
            int overlay,
            int color) {
        Vector3f scratch = new Vector3f();
        for (ModelPart.Polygon side : sides) {
            float low = Float.MAX_VALUE;
            float high = -Float.MAX_VALUE;
            for (ModelPart.Vertex corner : side.vertices) {
                low = Math.min(low, corner.pos.y);
                high = Math.max(high, corner.pos.y);
            }
            float from = low;
            if (high - low > EPSILON) {
                for (int i = 0; i <= PIECES; i++) {
                    float to = bend.joint() + Bend.HALF * (2.0F * i / PIECES - 1);
                    if (to > from + EPSILON && to < high - EPSILON) {
                        piece(side, from, to, low, bend, pose, out, light, overlay, color, scratch);
                        from = to;
                    }
                }
            }
            piece(side, from, high, low, bend, pose, out, light, overlay, color, scratch);
        }
    }

    // The part of a side between two heights. An end's side is all at one height.
    private static void piece(
            ModelPart.Polygon side,
            float from,
            float to,
            float low,
            Bend bend,
            PoseStack.Pose pose,
            VertexConsumer out,
            int light,
            int overlay,
            int color,
            Vector3f scratch) {
        ModelPart.Vertex[] corners = side.vertices;
        for (int i = 0; i < corners.length; i++) {
            ModelPart.Vertex corner = corners[i];
            float y = corner.pos.y - low < EPSILON ? from : to;
            float u = corner.u;
            float v = corner.v;
            // The corner above or below this one: of its two neighbors, the one at another height.
            ModelPart.Vertex next = corners[(i + 1) % corners.length];
            ModelPart.Vertex other =
                    Math.abs(next.pos.y - corner.pos.y) > EPSILON
                            ? next
                            : corners[(i + corners.length - 1) % corners.length];
            float height = other.pos.y - corner.pos.y;
            if (Math.abs(height) > EPSILON) {
                float part = (y - corner.pos.y) / height;
                u += (other.u - u) * part;
                v += (other.v - v) * part;
            }
            // Turned as the surface is right there, which shades the bend smoothly.
            Vector3f normal = bend.turn(scratch.set(side.normal), y);
            pose.transformNormal(normal, normal);
            float nx = normal.x;
            float ny = normal.y;
            float nz = normal.z;
            Vector3f at = bend.move(scratch.set(corner.pos.x, y, corner.pos.z)).div(16);
            pose.pose().transformPosition(at);
            out.addVertex(at.x, at.y, at.z, color, u, v, overlay, light, nx, ny, nz);
        }
    }
}
