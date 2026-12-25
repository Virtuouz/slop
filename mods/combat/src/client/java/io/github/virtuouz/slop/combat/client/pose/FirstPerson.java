package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Channel;
import io.github.virtuouz.slop.combat.impl.pose.Frame;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.RollPose;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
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

    // Where the shoulder of the arm with the weapon is, beside, above and in front of the eyes.
    private static final Vector3f SHOULDER = new Vector3f(0.5F, -0.78F, -0.2F);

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
        if (main && shown.body() != null && posable(player, hand, stack)) {
            // Until the new weapon comes up, the game still lowers the last one.
            boolean last = stack.getItem() != player.getMainHandItem().getItem();
            float down = last ? lowered : (float) shown.body().lowered();
            poseStack.translate(0, -0.7F * down, 0);
            drawn(player, stack, shown.body(), shown.flash(), arm, poseStack, buffers, light);
        } else if (frame != null && posable(player, hand, stack)) {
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

    /** A weapon with drawn animations, and the arm that holds it. */
    private static void drawn(
            AbstractClientPlayer player,
            ItemStack stack,
            PlayerPoses.Body body,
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
        double[] pose = body.pose();
        Vector3f hand = numbers(pose, Channel.VIEW_HAND, side);
        Vector3f flat = numbers(pose, Channel.VIEW_FLAT, side);
        int at = Channel.VIEW_BLADE.at();
        Vector3f blade = ItemGrip.vector(Frame.direction(pose[at], pose[at + 1]), side, 1, -1);
        if (!player.isInvisible()) {
            Vector3f forearm = arm(player, hand, side, poseStack, buffers, light);
            hand.add(new Vector3f(blade).mul(Skeleton.slide(blade.dot(forearm))));
        }
        poseStack.pushPose();
        poseStack.translate(hand.x, hand.y, hand.z);
        poseStack.mulPose(item.turn(blade, flat));
        poseStack.translate(-item.grip().x, -item.grip().y, -item.grip().z);
        Minecraft.getInstance()
                .gameRenderer
                .itemInHandRenderer
                .renderItem(player, stack, context, left, poseStack, buffers, light);
        poseStack.popPose();
        if (flash > 0) {
            Vector3f spot = blade.mul((float) Frame.BLADE * 0.6F).add(hand);
            Flash.draw(poseStack, buffers, spot, 0.34F, (float) flash);
        }
    }

    private static Vector3f numbers(double[] pose, Channel channel, float side) {
        int at = channel.at();
        return new Vector3f((float) pose[at] * side, (float) pose[at + 1], (float) -pose[at + 2]);
    }

    /**
     * The own arm, from a shoulder out of sight to the weapon's grip, with the elbow bent.
     *
     * @return where the forearm points
     */
    private static Vector3f arm(
            AbstractClientPlayer player,
            Vector3f hand,
            float side,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player)
                instanceof PlayerRenderer renderer)) {
            return new Vector3f();
        }
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        PlayerSkin skin = player.getSkin();
        // The model is upside down and back to front, and counts in pixels.
        Vector3f target = new Vector3f(-hand.x, -hand.y, hand.z).mul(16);
        Vector3f shoulder = new Vector3f(SHOULDER).mul(-side * 16, -16, 16);
        // The shoulder follows a hand that reaches further than the arm does.
        Vector3f back = new Vector3f(shoulder).sub(target);
        float reach = Skeleton.ARM - 0.3F;
        if (back.length() > reach) {
            shoulder.set(back.normalize(reach).add(target));
        }
        float aside = skin.model() == PlayerSkin.Model.SLIM ? 0.5F : 1;
        Vector3f elbow = new Vector3f(-side * 0.7F, 0.8F, 0.3F);
        Limb limb = Skeleton.arm(shoulder, target, elbow, -side * aside);
        boolean right = side > 0;
        ModelPart sleeve = right ? model.rightSleeve : model.leftSleeve;
        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(180));
        part(
                right ? model.rightArm : model.leftArm,
                limb,
                poseStack,
                buffers,
                RenderType.entitySolid(skin.texture()),
                light);
        if (player.isModelPartShown(
                right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE)) {
            RenderType layer = RenderType.entityTranslucent(skin.texture());
            part(sleeve, limb, poseStack, buffers, layer, light);
        }
        poseStack.popPose();
        Vector3f forearm = limb.end().transform(new Vector3f(0, 1, 0));
        return forearm.set(-forearm.x, -forearm.y, forearm.z);
    }

    private static void part(
            ModelPart part,
            Limb limb,
            PoseStack poseStack,
            MultiBufferSource buffers,
            RenderType type,
            int light) {
        PartPose before = part.storePose();
        boolean visible = part.visible;
        Vector3f turn = Limb.angles(limb.turn());
        part.setPos(limb.at().x, limb.at().y, limb.at().z);
        part.setRotation(turn.x, turn.y, turn.z);
        part.visible = true;
        Bending.set(part, limb.bend());
        part.render(poseStack, buffers.getBuffer(type), light, OverlayTexture.NO_OVERLAY);
        Bending.set(part, Bend.NONE);
        part.visible = visible;
        part.loadPose(before);
    }
}
