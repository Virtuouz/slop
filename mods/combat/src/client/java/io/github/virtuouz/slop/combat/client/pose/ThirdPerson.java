package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.impl.pose.Frame;
import io.github.virtuouz.slop.combat.impl.pose.RollPose;
import io.github.virtuouz.slop.combat.impl.pose.RollPose.Part;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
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
    // A hand is this far from its shoulder, in the model's pixels.
    private static final float ARM = 10;

    private static boolean handOnly;
    // Models whose head and body were moved off the middle, which vanilla never moves back.
    private static final Set<PlayerModel<?>> MOVED = Collections.newSetFromMap(new WeakHashMap<>());

    private ThirdPerson() {}

    /** Vanilla draws the own bare arm with the same model, which the pose must leave alone. */
    public static void handOnly(boolean drawing) {
        handOnly = drawing;
    }

    /** After the model has taken vanilla's pose. */
    public static void pose(PlayerModel<?> model, LivingEntity entity, float partialTick) {
        if (MOVED.remove(model)) {
            model.head.x = 0;
            model.head.z = 0;
            model.body.x = 0;
            model.body.z = 0;
        }
        if (handOnly || !(entity instanceof Player player)) {
            return;
        }
        PlayerPoses.Shown shown = PlayerPoses.of(player, partialTick);
        if (shown == null) {
            return;
        }
        if (!player.isFallFlying() && !player.isVisuallySwimming()) {
            arms(model, player, shown, partialTick);
        }
        if (shown.roll() >= 0) {
            tuck(model, (float) RollPose.tuck(shown.roll()));
        }
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
    }

    private static void arms(
            PlayerModel<?> model, Player player, PlayerPoses.Shown shown, float partialTick) {
        Frame frame = shown.frame();
        Frame other = shown.off();
        if (frame == null && other == null || player.isUsingItem()) {
            return;
        }
        float side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        ModelPart main = side > 0 ? model.rightArm : model.leftArm;
        ModelPart off = side > 0 ? model.leftArm : model.rightArm;
        // The body turns, and the shoulders with it, as in vanilla's own swing. The off hand's
        // weapon turns it the other way, so two that strike at once leave it square.
        model.body.yRot = side * (turn(frame) - turn(other));
        model.rightArm.x = -(float) Math.cos(model.body.yRot) * 5;
        model.rightArm.z = (float) Math.sin(model.body.yRot) * 5;
        model.leftArm.x = -model.rightArm.x;
        model.leftArm.z = -model.rightArm.z;
        // The weapon that leans furthest in sets the stance.
        boolean mirrored = frame == null || other != null && lean(other) > lean(frame);
        Frame leading = mirrored ? other : frame;
        if (!player.isCrouching() && !player.isPassenger()) {
            stance(
                    model,
                    player,
                    leading,
                    mirrored ? -side : side,
                    (float) leading.weight(),
                    partialTick);
        }
        if (frame != null) {
            float weight = (float) frame.weight();
            Vector3f aim = looking(model, frame.arm(), side);
            point(main, aim, weight);
            if (shown.twoHanded()) {
                // The other hand takes the grip just behind the first.
                Vector3f hand = new Vector3f(aim).mul(ARM - 1).add(main.x, main.y, main.z);
                point(off, hand.sub(off.x, off.y, off.z).normalize(), weight);
            }
        }
        if (other != null) {
            point(off, looking(model, other.arm(), -side), (float) other.weight());
        }
    }

    private static float turn(Frame frame) {
        return frame == null ? 0 : (float) (Math.toRadians(frame.twist()) * frame.weight());
    }

    private static double lean(Frame frame) {
        return frame.lean() * frame.weight();
    }

    /**
     * The upper body bends from the hips, and whoever stands still steps into a hard hit with the
     * front foot. Walking legs are left to walk.
     */
    private static void stance(
            PlayerModel<?> model,
            Player player,
            Frame frame,
            float side,
            float weight,
            float partialTick) {
        float bend = (float) Math.toRadians(frame.lean()) * weight;
        float still = Math.clamp(1 - 4 * player.walkAnimation.speed(partialTick), 0, 1);
        float step = (float) Math.clamp(frame.lean() / 24, 0, 1) * weight * still;
        // Legs apart, the hips come down so that the feet stay on the ground.
        float drop = 12 * (1 - (float) Math.cos(0.45F * step));
        float forward = -12 * (float) Math.sin(bend);
        float down = 12 * (1 - (float) Math.cos(bend)) + drop;
        float x = forward * (float) Math.sin(model.body.yRot);
        float z = forward * (float) Math.cos(model.body.yRot);
        model.body.xRot += bend;
        for (ModelPart part : new ModelPart[] {model.head, model.body}) {
            part.x = x;
            part.z = z;
            part.y += down;
        }
        for (ModelPart part : new ModelPart[] {model.rightArm, model.leftArm}) {
            part.x += x;
            part.z += z;
            part.y += down;
        }
        MOVED.add(model);
        // The foot across from the weapon goes in front.
        ModelPart front = side > 0 ? model.leftLeg : model.rightLeg;
        ModelPart rear = side > 0 ? model.rightLeg : model.leftLeg;
        front.xRot += (-0.5F - front.xRot) * step;
        rear.xRot += (0.4F - rear.xRot) * step;
        front.z -= step;
        front.y += drop;
        rear.y += drop;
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

    /** Draws the limbs in, from whatever pose the body is in and back into it. */
    private static void tuck(PlayerModel<?> model, float tuck) {
        bend(model.head, Part.HEAD, tuck);
        bend(model.body, Part.BODY, tuck);
        bend(model.rightArm, Part.RIGHT_ARM, tuck);
        bend(model.leftArm, Part.LEFT_ARM, tuck);
        bend(model.rightLeg, Part.RIGHT_LEG, tuck);
        bend(model.leftLeg, Part.LEFT_LEG, tuck);
        MOVED.add(model);
    }

    private static void bend(ModelPart part, Part which, float how) {
        RollPose.Limb limb = RollPose.limb(which, 1);
        // Tucked, nothing of vanilla's walking is left: at a roll's speed the legs would race.
        part.x += (limb.x() - part.x) * how;
        part.y += (limb.y() - part.y) * how;
        part.z += (limb.z() - part.z) * how;
        part.xRot += wrap(limb.xRot() - part.xRot) * how;
        part.yRot -= wrap(part.yRot) * how;
        part.zRot += wrap(limb.zRot() - part.zRot) * how;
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
        // Around its own middle, and always down on the ground.
        List<Vector3f> corners = RollPose.corners(RollPose.tuck(shown.roll()));
        Vector3f middle = RollPose.middle(corners);
        poseStack.translate(middle.x, RollPose.height(corners, middle, turn), middle.z);
        poseStack.mulPose(turn);
        poseStack.translate(-middle.x, -middle.y, -middle.z);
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
        if (!(entity instanceof Player player) || stack.isEmpty() || player.isUsingItem()) {
            return;
        }
        PlayerPoses.Shown shown = PlayerPoses.of(player, partialTick);
        if (shown == null) {
            return;
        }
        Frame frame = arm == player.getMainArm() ? shown.frame() : shown.off();
        if (frame == null) {
            return;
        }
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
