package io.github.virtuouz.slop.armor.client.shell;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Finds out how a part of the player model is bent, whoever bends it: Slop Combat does, and armor
 * must not need it. A part that copies the player's draws five small squares, one above the other
 * around the joint, and they tell where they end up.
 */
public final class Bends {
    // Half of the stretch that bends, in pixels. The limbs bend at 6 from their top, the waist at
    // 8.
    private static final int HALF = 2;
    private static final Bends LIMB = new Bends(6 - 2);
    private static final Bends LEG = new Bends(6);
    private static final Bends WAIST = new Bends(8);

    private final ModelPart probe;
    private final int joint;

    /**
     * @param joint how far down from the part's pivot. An arm turns 2 pixels below its top
     */
    private Bends(int joint) {
        this.joint = joint;
        List<ModelPart.Cube> squares = new ArrayList<>();
        for (int level = 0; level < ShellModel.LEVELS; level++) {
            squares.add(
                    new ModelPart.Cube(
                            0,
                            0,
                            0,
                            joint - HALF + level,
                            0,
                            16,
                            0,
                            16,
                            0,
                            0,
                            0,
                            false,
                            64,
                            64,
                            EnumSet.of(Direction.UP)));
        }
        probe = new ModelPart(squares, Map.of());
    }

    /** How this limb bends, or null if it can't: the head, and cloth that hangs from the belt. */
    @Nullable
    static Bends of(ShellModel.Limb limb) {
        return switch (limb) {
            case RIGHT_ARM, LEFT_ARM -> LIMB;
            case RIGHT_LEG, LEFT_LEG -> LEG;
            case BODY -> WAIST;
            default -> null;
        };
    }

    /**
     * Moves to where a bend takes what sits at this height on a leg, or on the body.
     *
     * @param part the player's own, posed for this frame, and the pose already at its pivot
     * @param height how far down from the pivot, in pixels
     */
    public static void follow(PoseStack pose, ModelPart part, boolean leg, float height) {
        Bends bends = leg ? LEG : WAIST;
        Matrix4f[] bend = bends.read(part);
        if (bend != null) {
            pose.mulPose(bend[bends.level(height)]);
        }
    }

    /** How a belt is moved that sits below the waist. */
    static Bends waist() {
        return WAIST;
    }

    /** How far down from the part's pivot a level is, in pixels. */
    int height(int level) {
        return joint - HALF + level;
    }

    /** The level nearest to a height, for what lies above the bend the first. */
    int level(float height) {
        return Math.clamp(Math.round(height - height(0)), 0, ShellModel.LEVELS - 1);
    }

    /**
     * How each level is moved, or null if the part is straight.
     *
     * @param part the player's own, posed for this frame
     */
    @Nullable
    Matrix4f[] read(ModelPart part) {
        probe.copyFrom(part);
        // Only the bend is asked for, not where the whole part is.
        probe.loadPose(PartPose.ZERO);
        Corners corners = new Corners();
        probe.render(new PoseStack(), corners, 0, 0);
        if (corners.count != ShellModel.LEVELS * 4) {
            return null;
        }
        Matrix4f[] levels = new Matrix4f[ShellModel.LEVELS];
        boolean bent = false;
        for (int level = 0; level < levels.length; level++) {
            int at = level * 12;
            float[] p = corners.at;
            // In this order: x, none, z, both. The sides are one block long.
            float ox = p[at + 3];
            float oy = p[at + 4];
            float oz = p[at + 5];
            float xx = p[at] - ox;
            float xy = p[at + 1] - oy;
            float xz = p[at + 2] - oz;
            float zx = p[at + 6] - ox;
            float zy = p[at + 7] - oy;
            float zz = p[at + 8] - oz;
            float yx = zy * xz - zz * xy;
            float yy = zz * xx - zx * xz;
            float yz = zx * xy - zy * xx;
            float height = height(level) / 16F;
            levels[level] =
                    new Matrix4f(
                            xx,
                            xy,
                            xz,
                            0,
                            yx,
                            yy,
                            yz,
                            0,
                            zx,
                            zy,
                            zz,
                            0,
                            ox - yx * height,
                            oy - yy * height,
                            oz - yz * height,
                            1);
            bent |= Math.abs(yy - 1) > 1e-5F || Math.abs(xx - 1) > 1e-5F;
        }
        return bent ? levels : null;
    }

    /** Takes the corners instead of drawing them. */
    private static final class Corners implements VertexConsumer {
        private final float[] at = new float[ShellModel.LEVELS * 12];
        private int count;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (count < ShellModel.LEVELS * 4) {
                at[count * 3] = x;
                at[count * 3 + 1] = y;
                at[count * 3 + 2] = z;
            }
            count++;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }
}
