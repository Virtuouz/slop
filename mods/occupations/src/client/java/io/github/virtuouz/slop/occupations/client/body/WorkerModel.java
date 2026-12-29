package io.github.virtuouz.slop.occupations.client.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.core.client.Limbs;
import io.github.virtuouz.slop.occupations.client.clip.Motion;
import io.github.virtuouz.slop.occupations.client.clip.Stance;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The bones of a player, so that any armor sits on them, with boxes of our own in place of the
 * game's. All mobs with an occupation share it.
 */
final class WorkerModel extends HumanoidModel<Mob> {
    // In pixels, y down from the neck.
    private static final float BELT = 12;
    private static final float SHOULDER = 2;
    private static final float THIGH = 6;
    private static final float ELBOW = Limb.RIGHT_ARM.joint;
    private static final float KNEE = Limb.RIGHT_LEG.joint;
    private static final float HAND = 10;

    private static final float RADIANS = Mth.DEG_TO_RAD;

    /** What is loose swings this far while standing, and with the steps. */
    private static final float SWAY = 0.03F;

    // The back of a head with a helmet, and how far behind the neck a load on a bare back begins.
    private static final float NAPE = 5.2F;
    private static final float CROWN = 9;
    private static final float LOAD = 6.6F;
    // A load stands on its lower end, and leans back by itself this much a pixel.
    private static final float FOOT = 11;
    private static final float SLOPE = 0.15F;

    private static final float MOST_TILT = 0.7F;

    // Of the mob that is drawn now.
    private Fit fit = Fit.BARE;
    @Nullable private BoxModel shape;
    @Nullable private BoxModel load;
    private float sway;
    private float ears;
    private float tilt;

    WorkerModel() {
        super(bones());
    }

    /** The parts of a player without anything on them. */
    static ModelPart bones() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        bone(root, "head", 0, 0);
        bone(root, "hat", 0, 0);
        bone(root, "body", 0, 0);
        bone(root, "right_arm", -5, SHOULDER);
        bone(root, "left_arm", 5, SHOULDER);
        bone(root, "right_leg", -2, BELT);
        bone(root, "left_leg", 2, BELT);
        return LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }

    private static void bone(PartDefinition root, String name, float x, float y) {
        root.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.offset(x, y, 0));
    }

    /** Before the mob is posed. */
    void show(Fit worn, @Nullable BoxModel look, @Nullable BoxModel carried) {
        fit = worn;
        shape = look;
        load = carried;
    }

    @Nullable
    BoxModel load() {
        return load;
    }

    @Override
    public void setupAnim(
            Mob mob, float walked, float speed, float age, float headYaw, float headPitch) {
        Stance stance = Motion.of(mob, walked, speed, age, riding);
        // Keep looking ahead as the renderer tips the whole body forward.
        if (mob.isFallFlying()) {
            headPitch -= 60 * Math.min(1, (mob.getFallFlyingTicks() + age - mob.tickCount) / 5);
        }
        pose(stance, headYaw, headPitch);
        float steps = Math.min(1, speed);
        sway =
                SWAY * Mth.sin(age * 0.07F + mob.getId())
                        + 2 * SWAY * steps * Mth.sin(walked * 0.6662F);
        ears = 0.06F * Mth.sin(age * 0.09F + mob.getId()) + 0.12F * steps * Mth.sin(walked);
    }

    void pose(Stance stance, float headYaw, float headPitch) {
        // Who leans turns around the belt, and the legs stay under it.
        Quaternionf lean = turn(stance.body(0), stance.body(1), stance.body(2));
        boolean bends = bend(stance);
        float right = reach(stance, false, bends);
        float left = reach(stance, true, bends);
        // The foot that reaches further down stands.
        float drop = 2 * THIGH - Math.max(right, left);
        lean(body, 0, 0, lean, drop);
        set(body, lean);
        lean(head, 0, 0, lean, drop);
        head.setRotation(
                (headPitch - stance.head(0)) * RADIANS,
                (headYaw - stance.head(1)) * RADIANS,
                stance.head(2) * RADIANS);
        for (int side = 0; side < 2; side++) {
            boolean isLeft = side == 1;
            ModelPart arm = isLeft ? leftArm : rightArm;
            lean(arm, isLeft ? 5 : -5, SHOULDER, lean, drop);
            // Without an elbow the arm points where the hand would be.
            float straight = bends ? 0 : stance.elbow(isLeft) / 2;
            set(
                    arm,
                    new Quaternionf(lean)
                            .mul(
                                    turn(
                                            stance.arm(isLeft, 0) + straight,
                                            stance.arm(isLeft, 1),
                                            stance.arm(isLeft, 2))));
            ModelPart leg = isLeft ? leftLeg : rightLeg;
            leg.setPos(isLeft ? 2 : -2, BELT + drop, 0);
            float stiff = bends ? 0 : stance.knee(isLeft) / 2;
            set(
                    leg,
                    turn(
                            stance.leg(isLeft, 0) + stiff,
                            stance.leg(isLeft, 1),
                            stance.leg(isLeft, 2)));
        }
        hat.copyFrom(head);
        tilt = tilt();
    }

    /** Who leans or looks up would put the head through a load that doesn't give way. */
    private float tilt() {
        Quaternionf turn = rotation(body).conjugate().mul(rotation(head));
        float most = 0;
        for (int corner = 0; corner < 4; corner++) {
            float x = corner % 2 == 0 ? NAPE : -NAPE;
            Vector3f at = new Vector3f(x, corner < 2 ? -CROWN : 0, NAPE).rotate(turn);
            float room = LOAD + fit.back() - Fit.SKIN - SLOPE * at.y;
            most = Math.max(most, (float) Math.atan2(at.z - room, FOOT - at.y));
        }
        return Math.min(most, MOST_TILT);
    }

    private static Quaternionf rotation(ModelPart part) {
        return new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
    }

    private boolean bend(Stance stance) {
        Limbs.bend(rightArm, ELBOW, -stance.elbow(false) * RADIANS);
        Limbs.bend(leftArm, ELBOW, -stance.elbow(true) * RADIANS);
        Limbs.bend(rightLeg, KNEE, -stance.knee(false) * RADIANS);
        return Limbs.bend(leftLeg, KNEE, -stance.knee(true) * RADIANS);
    }

    /** So that no bend is left for whatever is drawn next. */
    void straighten() {
        Limbs.bend(rightArm, ELBOW, 0);
        Limbs.bend(leftArm, ELBOW, 0);
        Limbs.bend(rightLeg, KNEE, 0);
        Limbs.bend(leftLeg, KNEE, 0);
    }

    /** How far down a foot reaches from the hip. */
    private static float reach(Stance stance, boolean left, boolean bends) {
        float thigh = stance.leg(left, 0) * RADIANS;
        float knee = stance.knee(left) * RADIANS;
        return bends
                ? THIGH * (Mth.cos(thigh) + Mth.cos(thigh + knee))
                : 2 * THIGH * Mth.cos(thigh + knee / 2);
    }

    /** From the files' way of counting to the game's. */
    private static Quaternionf turn(float x, float y, float z) {
        return new Quaternionf().rotationZYX(z * RADIANS, -y * RADIANS, -x * RADIANS);
    }

    private static void set(ModelPart part, Quaternionf turned) {
        // JOML's own getEulerAnglesZYX is wrong in the game's version of it.
        Matrix3f m = turned.get(new Matrix3f());
        part.setRotation(
                (float) Math.atan2(m.m12, m.m22),
                (float) Math.asin(Math.clamp(-m.m02, -1, 1)),
                (float) Math.atan2(m.m01, m.m00));
    }

    private static void lean(ModelPart part, float x, float y, Quaternionf lean, float drop) {
        Vector3f at = new Vector3f(x, y - BELT, 0).rotate(lean);
        part.setPos(at.x, at.y + BELT + drop, at.z);
    }

    @Override
    public void translateToHand(HumanoidArm side, PoseStack pose) {
        super.translateToHand(side, pose);
        Limbs.follow(getArm(side), pose, HAND);
    }

    @Override
    public void renderToBuffer(
            PoseStack pose, VertexConsumer out, int light, int overlay, int color) {
        if (shape != null) {
            int hidden = load == null ? 0 : load.hides();
            draw(shape, hidden, pose, out, light, overlay, color);
        }
    }

    void draw(
            BoxModel model,
            int hidden,
            PoseStack pose,
            VertexConsumer out,
            int light,
            int overlay,
            int color) {
        model.draw(fit, hidden, limb -> place(limb, pose), out, light, overlay, color);
    }

    PoseStack.Pose[] place(Limb limb, PoseStack pose) {
        pose.pushPose();
        ModelPart part =
                switch (limb) {
                    case HEAD, RIGHT_EAR, LEFT_EAR -> head;
                    case RIGHT_ARM -> rightArm;
                    case LEFT_ARM -> leftArm;
                    case RIGHT_LEG -> rightLeg;
                    case LEFT_LEG -> leftLeg;
                    default -> body;
                };
        part.translateAndRotate(pose);
        hang(limb, pose);
        PoseStack.Pose[] levels = new PoseStack.Pose[Limb.LEVELS];
        for (int level = 0; level < levels.length; level++) {
            if (limb.joint == 0) {
                levels[level] = level == 0 ? pose.last().copy() : levels[0];
                continue;
            }
            pose.pushPose();
            Limbs.follow(part, pose, limb.height(level));
            levels[level] = pose.last().copy();
            pose.popPose();
        }
        pose.popPose();
        return levels;
    }

    /** What hangs from the belt lies on the legs, and what hangs elsewhere sways. */
    private void hang(Limb limb, PoseStack pose) {
        float right = rightLeg.xRot - body.xRot;
        float left = leftLeg.xRot - body.xRot;
        switch (limb) {
            case RIGHT_TAIL -> hang(pose, -2, 11.4F, -2, Math.min(0, right) - 0.035F);
            case LEFT_TAIL -> hang(pose, 2, 11.4F, -2, Math.min(0, left) - 0.035F);
            case BACK_TAIL ->
                    hang(pose, 0, 11.4F, 2, Math.max(0.05F, Math.max(right, left)) + sway / 2);
            case FRONT -> hang(pose, 0, 11, -2, Math.min(0, Math.min(right, left)) - 0.035F);
            case BACK -> hang(pose, 0, 11, 2, Math.max(0.05F, Math.max(right, left)));
            case APRON -> hang(pose, 0, 11, -3, Math.min(0, Math.min(right, left)) * 0.9F);
            case GEAR -> giveWay(pose);
            case LOOSE -> {
                giveWay(pose);
                pose.translate(0, 0, 3 / 16F);
                pose.mulPose(Axis.ZP.rotation(sway));
            }
            case RIGHT_EAR -> {
                pose.translate(-5 / 16F, -6.3F / 16, 0.4F / 16);
                pose.mulPose(Axis.ZP.rotation(ears));
            }
            case LEFT_EAR -> {
                pose.translate(5 / 16F, -6.3F / 16, 0.4F / 16);
                pose.mulPose(Axis.ZP.rotation(-ears));
            }
            default -> {}
        }
    }

    private void giveWay(PoseStack pose) {
        float z = (LOAD + fit.back() - Fit.SKIN) / 16;
        pose.translate(0, FOOT / 16, z);
        pose.mulPose(Axis.XP.rotation(-tilt));
        pose.translate(0, -FOOT / 16, -z);
    }

    private static void hang(PoseStack pose, float x, float y, float z, float angle) {
        pose.translate(x / 16, y / 16, z / 16);
        pose.mulPose(Axis.XP.rotation(Mth.clamp(angle, -2, 1.6F)));
    }
}
