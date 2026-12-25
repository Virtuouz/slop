package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.impl.pose.Frame;
import io.github.virtuouz.slop.combat.impl.pose.RollPose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The hands in one's own view. Only they move: the view is never turned or tilted, which is what
 * makes people sick.
 */
public final class FirstPerson {
    // Where vanilla holds an item at rest.
    private static final Vector3f REST = new Vector3f(0.56F, -0.52F, -0.72F);

    private FirstPerson() {}

    /** Vanilla's drawing of a bare arm, rising from below as {@code lowered} goes to 0. */
    @FunctionalInterface
    public interface Arm {
        void draw(float lowered, HumanoidArm side);
    }

    public static void render(
            AbstractClientPlayer player,
            float partialTick,
            InteractionHand hand,
            ItemStack stack,
            float lowered,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            Arm bareArm,
            Runnable vanilla) {
        PlayerPoses.Shown shown = PlayerPoses.of(player, partialTick);
        if (shown == null || player.isScoping()) {
            vanilla.run();
            return;
        }
        boolean main = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
        poseStack.pushPose();
        boolean bare = !main && stack.isEmpty() && !player.isInvisible();
        if (shown.roll() >= 0 && bare) {
            // The other hand comes up and reaches for the ground, toward the middle.
            float duck = (float) RollPose.duck(shown.roll());
            float side = arm == HumanoidArm.RIGHT ? 1 : -1;
            poseStack.translate(-side * 0.2F * duck, 0.14F * duck, 0);
            bareArm.draw(1 - duck, arm);
        } else if (shown.roll() >= 0) {
            roll(player, partialTick, shown, arm, poseStack);
        }
        Frame frame = main ? shown.frame() : shown.off();
        if (frame != null && posable(player, hand, stack)) {
            weapon(player, stack, frame, lowered, shown.flash(), arm, poseStack, buffers, light);
        } else {
            vanilla.run();
        }
        poseStack.popPose();
    }

    /** Items with a picture of their own for being used keep vanilla's movement. */
    private static boolean posable(
            AbstractClientPlayer player, InteractionHand hand, ItemStack stack) {
        return !stack.isEmpty()
                && !stack.is(Items.FILLED_MAP)
                && !(stack.getItem() instanceof CrossbowItem)
                && !(player.isUsingItem() && player.getUsedItemHand() == hand)
                && !player.isAutoSpinAttack();
    }

    private static void roll(
            AbstractClientPlayer player,
            float partialTick,
            PlayerPoses.Shown shown,
            HumanoidArm arm,
            PoseStack poseStack) {
        float duck = (float) RollPose.duck(shown.roll());
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        // How much of the roll goes to the right.
        double yaw = Math.toRadians(player.getViewYRot(partialTick));
        float right = (float) (-shown.rollX() * Math.cos(yaw) - shown.rollZ() * Math.sin(yaw));
        poseStack.translate((right * 0.14F - side * 0.2F) * duck, -0.05F * duck, 0);
        poseStack.translate(side * REST.x, REST.y, REST.z);
        // Mostly in the plane of the screen, so that the weapon isn't seen edge-on.
        poseStack.mulPose(Axis.ZP.rotationDegrees((side * 75 - right * 25) * duck));
        poseStack.mulPose(Axis.XP.rotationDegrees(-22 * duck));
        poseStack.translate(-side * REST.x, -REST.y, -REST.z);
    }

    private static void weapon(
            AbstractClientPlayer player,
            ItemStack stack,
            Frame frame,
            float lowered,
            double flash,
            HumanoidArm arm,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light) {
        boolean left = arm == HumanoidArm.LEFT;
        float side = left ? -1 : 1;
        ItemDisplayContext context =
                left
                        ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                        : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        ItemGrip item = ItemGrip.of(player, stack, context, left);
        float weight = (float) frame.weight();
        // The game lowers the item after an attack. What shows of its pose does as well.
        Vector3f rest =
                new Vector3f(side * REST.x, REST.y - 0.6F * lowered, REST.z).add(item.grip());
        Vector3f grip = rest.lerp(ItemGrip.vector(frame.hand(), side, 1, -1), weight);
        Vector3f blade = ItemGrip.vector(frame.blade(), side, 1, -1);
        Quaternionf turn =
                new Quaternionf()
                        .slerp(
                                item.turn(blade, ItemGrip.vector(frame.face(), side, 1, -1)),
                                weight);
        poseStack.pushPose();
        poseStack.translate(grip.x, grip.y, grip.z);
        poseStack.mulPose(turn);
        poseStack.translate(-item.grip().x, -item.grip().y, -item.grip().z);
        Minecraft.getInstance()
                .gameRenderer
                .itemInHandRenderer
                .renderItem(player, stack, context, left, poseStack, buffers, light);
        poseStack.popPose();
        if (flash > 0) {
            Vector3f at = blade.mul((float) Frame.BLADE * 0.6F).add(grip);
            Flash.draw(poseStack, buffers, at, 0.34F, (float) flash);
        }
    }
}
