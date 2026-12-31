package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.core.client.Limbs;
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

    /** The slim model offsets the pivot before turning. Its item still starts one pixel aside. */
    public static void hand(ModelPart part, PoseStack stack) {
        Bend bend = of(part);
        if (bend.wrist() == null || Math.abs(bend.aside()) != .5F) {
            follow(part, stack);
            return;
        }
        float shift = bend.aside() / 16;
        var undo = ThirdPerson.turned(part).transformInverse(new Vector3f(shift, 0, 0));
        stack.translate(undo.x, undo.y, undo.z);
        follow(part, stack);
        stack.translate(-shift, 0, 0);
    }

    /** Goes to the far end of a bent part, for what hangs there, such as an item in the hand. */
    public static void follow(ModelPart part, PoseStack poseStack) {
        follow(part, poseStack, Float.MAX_VALUE);
        Bend bend = of(part);
        if (bend.wrist() != null) {
            float x = bend.aside() / 16;
            float y = Skeleton.ARM / 16;
            poseStack.translate(x, y, 0);
            poseStack.mulPose(bend.wrist());
            poseStack.translate(-x, -y, 0);
        }
    }

    /** Goes to where the bend takes what sits at a height, down from the part's pivot. */
    private static void follow(ModelPart part, PoseStack poseStack, float height) {
        Bend bend = of(part);
        if (bend.straight()) {
            return;
        }
        // Below the bend all is moved alike.
        float y = Math.min(height, bend.joint() + Bend.HALF);
        float how = bend.part(y);
        Vector3f at = bend.move(new Vector3f(0, y, 0));
        poseStack.translate(at.x / 16, at.y / 16, at.z / 16);
        poseStack.mulPose(
                new Quaternionf().rotationX(bend.angle() * how).rotateY(bend.twist() * how));
        poseStack.translate(0, -y / 16, 0);
    }

    /** For bodies that aren't a player's, see {@link Limbs}. */
    public static final Limbs.Joints JOINTS =
            new Limbs.Joints() {
                @Override
                public void bend(ModelPart limb, float joint, float angle) {
                    set(limb, angle == 0 ? Bend.NONE : new Bend(angle, joint, 0));
                }

                @Override
                public void follow(ModelPart limb, PoseStack pose, float height) {
                    Bending.follow(limb, pose, height);
                }
            };

    /**
     * A cut through a bent box: where its middle is and where its directions point, as they are to
     * be drawn. All corners at that height are found from it.
     */
    private static final class Cut {
        private final Vector3f at = new Vector3f();
        private final Vector3f x = new Vector3f();
        private final Vector3f z = new Vector3f();
        private final Vector3f normalX = new Vector3f();
        private final Vector3f normalY = new Vector3f();
        private final Vector3f normalZ = new Vector3f();
        private float y;

        void set(float height, Bend bend, PoseStack.Pose pose) {
            y = height;
            pose.pose().transformPosition(bend.move(at.set(0, y, 0)).div(16));
            bend.turn(normalX.set(1, 0, 0), y);
            bend.turn(normalY.set(0, 1, 0), y);
            bend.turn(normalZ.set(0, 0, 1), y);
            pose.pose().transformDirection(normalX, x).div(16);
            pose.pose().transformDirection(normalZ, z).div(16);
            pose.normal().transform(normalX);
            pose.normal().transform(normalY);
            pose.normal().transform(normalZ);
        }

        Vector3f normal(Vector3f of, Vector3f out) {
            return out.zero().fma(of.x, normalX).fma(of.y, normalY).fma(of.z, normalZ).normalize();
        }
    }

    // Everything is drawn by one thread, many boxes in every frame.
    private static final Cut[] CUTS = new Cut[2 * PIECES + 3];
    private static final Vector3f LOWER = new Vector3f();
    private static final Vector3f UPPER = new Vector3f();
    private static final Vector3f AT = new Vector3f();

    static {
        for (int i = 0; i < CUTS.length; i++) {
            CUTS[i] = new Cut();
        }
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
        float low = Float.MAX_VALUE;
        float high = -Float.MAX_VALUE;
        for (ModelPart.Polygon side : sides) {
            for (ModelPart.Vertex corner : side.vertices) {
                low = Math.min(low, corner.pos.y);
                high = Math.max(high, corner.pos.y);
            }
        }
        int last = 0;
        CUTS[0].set(low, bend, pose);
        for (int i = 0; i <= PIECES; i++) {
            float at = bend.joint() + Bend.HALF * (2.0F * i / PIECES - 1);
            if (at > CUTS[last].y + EPSILON && at < high - EPSILON) {
                CUTS[++last].set(at, bend, pose);
            }
        }
        if (bend.wrist() != null) {
            for (int i = 1; i <= PIECES; i++) {
                float at = Bend.CUFF + (Bend.PALM - Bend.CUFF) * i / PIECES;
                if (at > CUTS[last].y + EPSILON && at < high - EPSILON)
                    CUTS[++last].set(at, bend, pose);
            }
        }
        CUTS[++last].set(high, bend, pose);
        for (ModelPart.Polygon side : sides) {
            if (Math.abs(side.normal.y) > 0.5F) {
                // An end, all at one height.
                Cut end = side.vertices[0].pos.y - low < EPSILON ? CUTS[0] : CUTS[last];
                piece(side, end, end, low, out, light, overlay, color);
                continue;
            }
            for (int i = 0; i < last; i++) {
                piece(side, CUTS[i], CUTS[i + 1], low, out, light, overlay, color);
            }
        }
    }

    // The part of a side between two cuts.
    private static void piece(
            ModelPart.Polygon side,
            Cut from,
            Cut to,
            float low,
            VertexConsumer out,
            int light,
            int overlay,
            int color) {
        // Turned as the surface is right there, which shades the bend smoothly.
        Vector3f lower = from.normal(side.normal, LOWER);
        Vector3f upper = to.normal(side.normal, UPPER);
        ModelPart.Vertex[] corners = side.vertices;
        for (int i = 0; i < corners.length; i++) {
            ModelPart.Vertex corner = corners[i];
            boolean first = corner.pos.y - low < EPSILON;
            Cut cut = first ? from : to;
            Vector3f normal = first ? lower : upper;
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
                float part = (cut.y - corner.pos.y) / height;
                u += (other.u - u) * part;
                v += (other.v - v) * part;
            }
            Vector3f at = AT.set(cut.at).fma(corner.pos.x, cut.x).fma(corner.pos.z, cut.z);
            out.addVertex(
                    at.x, at.y, at.z, color, u, v, overlay, light, normal.x, normal.y, normal.z);
        }
    }
}
