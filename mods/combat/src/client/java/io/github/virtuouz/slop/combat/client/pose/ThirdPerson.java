package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.impl.pose.Frame;
import io.github.virtuouz.slop.combat.impl.pose.RollPose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The body as others see it, and oneself from outside. The hitbox stays as it is. */
public final class ThirdPerson {
    // The height, in blocks, around which a tucked body turns, and how far it sinks.
    private static final float MIDDLE = 1.15F;
    private static final float SINK = 0.52F;
    // A hand is this far from its shoulder, in the model's pixels.
    private static final float ARM = 10;

    private static boolean handOnly;

    private ThirdPerson() {}

    /** Vanilla draws the own bare arm with the same model, which the pose must leave alone. */
    public static void handOnly(boolean drawing) {
        handOnly = drawing;
    }

    /** After the model has taken vanilla's pose. */
    public static void pose(PlayerModel<?> model, LivingEntity entity, float partialTick) {
        if (handOnly || !(entity instanceof Player player)) {
            return;
        }
        PlayerPoses.Shown shown = PlayerPoses.of(player, partialTick);
        if (shown == null) {
            return;
        }
        if (shown.roll() >= 0) {
            tuck(model, (float) RollPose.tuck(shown.roll()));
        } else if (!player.isFallFlying() && !player.isVisuallySwimming()) {
            arms(model, player, shown.frame(), shown.twoHanded());
        }
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
    }

    private static void arms(PlayerModel<?> model, Player player, Frame frame, boolean both) {
        if (frame == null || player.isUsingItem()) {
            return;
        }
        float side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        float weight = (float) frame.weight();
        ModelPart main = side > 0 ? model.rightArm : model.leftArm;
        ModelPart off = side > 0 ? model.leftArm : model.rightArm;
        // The body turns, and the shoulders with it, as in vanilla's own swing.
        model.body.yRot = side * (float) Math.toRadians(frame.twist()) * weight;
        model.rightArm.x = -(float) Math.cos(model.body.yRot) * 5;
        model.rightArm.z = (float) Math.sin(model.body.yRot) * 5;
        model.leftArm.x = -model.rightArm.x;
        model.leftArm.z = -model.rightArm.z;
        Vector3f aim = looking(model, frame.arm(), side);
        point(main, aim, weight);
        if (both) {
            // The other hand takes the grip just behind the first.
            Vector3f hand = new Vector3f(aim).mul(ARM - 1).add(main.x, main.y, main.z);
            point(off, hand.sub(off.x, off.y, off.z).normalize(), weight);
        }
    }

    /** A direction of the pose, as the model counts: turned the way the head is. */
    private static Vector3f looking(PlayerModel<?> model, Vec3 direction, float side) {
        float pitch = Math.clamp(model.head.xRot, -1.0F, 1.0F);
        return ItemGrip.vector(direction, -side, -1, -1).rotateX(pitch).rotateY(model.head.yRot);
    }

    /** Turns an arm, which hangs straight down at rest, toward {@code aim}. */
    private static void point(ModelPart arm, Vector3f aim, float weight) {
        float x = -(float) Math.acos(Math.clamp(aim.y, -1.0F, 1.0F));
        float y = aim.x * aim.x + aim.z * aim.z < 1.0E-6F ? 0 : (float) Math.atan2(-aim.x, -aim.z);
        arm.xRot += wrap(x - arm.xRot) * weight;
        arm.yRot += wrap(y - arm.yRot) * weight;
        arm.zRot -= arm.zRot * weight;
    }

    private static float wrap(float angle) {
        return (float) Math.IEEEremainder(angle, Math.PI * 2);
    }

    private static void tuck(PlayerModel<?> model, float tuck) {
        bend(model.head, 0.7F, 0, tuck);
        bend(model.rightArm, -1.25F, -0.25F, tuck);
        bend(model.leftArm, -1.25F, 0.25F, tuck);
        bend(model.rightLeg, -1.9F, 0.12F, tuck);
        bend(model.leftLeg, -1.65F, -0.12F, tuck);
        model.body.yRot -= model.body.yRot * tuck;
    }

    private static void bend(ModelPart part, float x, float z, float how) {
        part.xRot += (x - part.xRot) * how;
        part.yRot -= part.yRot * how;
        part.zRot += (z - part.zRot) * how;
    }

    /**
     * The roll's somersault, after the entity was turned to face {@code bodyYaw}. Armor, cape, held
     * items and elytra turn with it.
     */
    public static void tumble(Player player, PoseStack poseStack, float bodyYaw, float partial) {
        PlayerPoses.Shown shown = PlayerPoses.of(player, partial);
        if (shown == null || shown.roll() < 0 || player.isPassenger() || player.isFallFlying()) {
            return;
        }
        Vector3f toward =
                new Vector3f((float) shown.rollX(), 0, (float) shown.rollZ())
                        .rotateY(-(float) Math.toRadians(180 - bodyYaw));
        Quaternionf turn =
                new Quaternionf()
                        .rotationAxis(
                                (float) Math.toRadians(RollPose.turn(shown.roll())),
                                new Vector3f(toward.z, 0, -toward.x).normalize());
        poseStack.translate(0, MIDDLE - SINK * (float) RollPose.tuck(shown.roll()), 0);
        poseStack.mulPose(turn);
        poseStack.translate(0, -MIDDLE, 0);
    }

    /**
     * Before the main hand's item is drawn: turns it about the grip so that its blade points where
     * the pose says.
     */
    public static void holdItem(
            PlayerModel<?> model,
            LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext context,
            HumanoidArm arm,
            PoseStack poseStack,
            MultiBufferSource buffers,
            float partialTick) {
        if (!(entity instanceof Player player)
                || arm != player.getMainArm()
                || stack.isEmpty()
                || player.isUsingItem()) {
            return;
        }
        PlayerPoses.Shown shown = PlayerPoses.of(player, partialTick);
        if (shown == null || shown.frame() == null || shown.roll() >= 0) {
            return;
        }
        Frame frame = shown.frame();
        boolean left = arm == HumanoidArm.LEFT;
        float side = left ? -1 : 1;
        ItemGrip item = ItemGrip.of(player, stack, context, left);
        ModelPart part = left ? model.leftArm : model.rightArm;
        // How the hand is turned in the model, to count the blade's direction from there.
        Quaternionf hand =
                new Quaternionf()
                        .rotationZYX(part.zRot, part.yRot, part.xRot)
                        .mul(Axis.XP.rotationDegrees(-90))
                        .mul(Axis.YP.rotationDegrees(180))
                        .conjugate();
        Vector3f blade = hand.transform(looking(model, frame.tool(), side));
        Vector3f face = hand.transform(looking(model, frame.toolFace(), side));
        Quaternionf turn = new Quaternionf().slerp(item.turn(blade, face), (float) frame.weight());
        Vector3f grip = item.grip();
        if (shown.flash() > 0) {
            Vector3f at = new Vector3f(blade).mul(0.45F).add(grip);
            Flash.draw(poseStack, buffers, at, 0.45F, (float) shown.flash());
        }
        poseStack.translate(grip.x, grip.y, grip.z);
        poseStack.mulPose(turn);
        poseStack.translate(-grip.x, -grip.y, -grip.z);
    }
}
