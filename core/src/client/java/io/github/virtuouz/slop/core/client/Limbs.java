package io.github.virtuouz.slop.core.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;

/**
 * Bends elbows and knees of models shaped like a player, with the armor on them. Slop Combat can do
 * it. Without a mod that can, {@link #bend} says so, every limb stays straight and {@link #follow}
 * goes nowhere, so a pose has to look right both ways.
 */
public final class Limbs {
    /** For the one mod that can. A later one takes the place of an earlier one. */
    public interface Joints {
        void bend(ModelPart limb, float joint, float angle);

        void follow(ModelPart limb, PoseStack pose, float height);
    }

    private static Joints joints;

    private Limbs() {}

    public static void provide(Joints value) {
        joints = value;
    }

    /**
     * Bends a limb until it is bent anew. Armor that copies the limb bends with it. A model that
     * several mobs share has to be put back with an angle of 0 after each of them.
     *
     * @param joint how far down from the limb's pivot it bends, in the model's pixels
     * @param angle in radians, below 0 forward as an elbow, above 0 back as a knee
     * @return whether anything can bend it
     */
    public static boolean bend(ModelPart limb, float joint, float angle) {
        if (joints == null) {
            return false;
        }
        joints.bend(limb, joint, angle);
        return true;
    }

    /**
     * Moves to where the bend takes what sits on a limb, such as an item in the hand.
     *
     * @param pose already at the limb's pivot and turned with it
     * @param height how far down from the pivot it sits, in the model's pixels
     */
    public static void follow(ModelPart limb, PoseStack pose, float height) {
        if (joints != null) {
            joints.follow(limb, pose, height);
        }
    }
}
