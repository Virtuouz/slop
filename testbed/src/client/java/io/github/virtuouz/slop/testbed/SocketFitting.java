package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.testbed.SocketKit.Part;
import io.github.virtuouz.slop.testbed.SocketKit.Socket;
import java.util.Locale;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/** Empty-handed stand for checking sockets before the actor tracks are available. */
public final class SocketFitting {
    @Nullable private static SocketKit selected;
    private static boolean marks;

    private SocketFitting() {}

    static void select(String[] args) {
        selected =
                args[1].equals("off") ? null : SocketKit.valueOf(args[1].toUpperCase(Locale.ROOT));
        marks = args.length > 2 && args[2].equals("marks");
    }

    public static void fit(
            LivingEntity entity,
            EntityModel<?> model,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        if (selected == null
                || !(entity instanceof LocalPlayer player)
                || !(model instanceof PlayerModel<?> body)
                || !player.getMainHandItem().isEmpty()
                || !player.getOffhandItem().isEmpty()) return;
        switch (selected) {
            case SHIELD -> arms(body, -75, 35, 64, 17);
            case SPLIT -> arms(body, -54, 70, 10, -100);
            case WHEEL -> arms(body, -8, 152, 61, -38);
            case ARCHER -> arms(body, -80, -30, -90, 0);
            case REACH -> arms(body, -55, 65, -18, -12);
            default -> arms(body, -50, 32, -48, -25);
        }
        if (selected == SocketKit.SPLIT
                || selected == SocketKit.SHIELD
                || selected == SocketKit.WHEEL) {
            body.leftLeg.setRotation(.38f, 0, -.34f);
            body.rightLeg.setRotation(selected == SocketKit.WHEEL ? -1.1f : -.34f, 0, .25f);
            body.leftPants.copyFrom(body.leftLeg);
            body.rightPants.copyFrom(body.rightLeg);
        }
        wear(
                selected,
                body,
                player.getSkin().model() == PlayerSkin.Model.SLIM,
                pose,
                buffers,
                light,
                marks);
    }

    private static void arms(PlayerModel<?> body, int rx, int rz, int lx, int lz) {
        body.rightArm.setRotation(rad(rx), 0, rad(rz));
        body.leftArm.setRotation(rad(lx), 0, rad(lz));
        body.rightSleeve.copyFrom(body.rightArm);
        body.leftSleeve.copyFrom(body.leftArm);
    }

    private static float rad(int degrees) {
        return (float) Math.toRadians(degrees);
    }

    /** Attach to an already posed player without changing the pose. */
    public static void wear(
            SocketKit kit,
            PlayerModel<?> body,
            boolean slim,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            boolean mark) {
        for (var entry : kit.mounts().entrySet()) {
            Part part = entry.getKey();
            Socket socket = entry.getValue();
            pose.pushPose();
            switch (socket) {
                case RIGHT, LEFT, FOREARM -> {
                    boolean right = socket == Socket.RIGHT;
                    var arm = right ? body.rightArm : body.leftArm;
                    arm.translateAndRotate(pose);
                    pose.translate(
                            (right ? -1 : 1) * (slim ? .5 : 1) / 16,
                            (socket == Socket.FOREARM ? 4.5 : 8) / 16,
                            0);
                    if (mark && socket != Socket.FOREARM)
                        (right ? SocketModels.STARBOARD : SocketModels.PORT)
                                .render(pose, buffers, light);
                    correct(part, pose);
                }
                case BACK -> {
                    body.body.translateAndRotate(pose);
                    pose.translate(0, 5. / 16, 4. / 16);
                    pose.mulPose(Axis.ZP.rotationDegrees(-42));
                }
                case HIP -> {
                    body.body.translateAndRotate(pose);
                    pose.translate(4. / 16, 11. / 16, 3. / 16);
                    pose.mulPose(Axis.XP.rotationDegrees(-130));
                }
            }
            SocketModels.draw(part, pose, buffers, light);
            pose.popPose();
        }
    }

    private static void correct(Part part, PoseStack pose) {
        switch (part) {
            case OBLONG -> {
                pose.mulPose(Axis.XP.rotationDegrees(-64));
                pose.mulPose(Axis.ZP.rotationDegrees(11));
                pose.mulPose(Axis.YP.rotationDegrees(180));
            }
            case RIM -> pose.mulPose(Axis.XP.rotationDegrees(48));
            case BRACER -> {}
            case BOW -> pose.mulPose(Axis.XP.rotationDegrees(90));
            case ARROW -> {
                pose.mulPose(Axis.XP.rotationDegrees(170));
                pose.mulPose(Axis.YP.rotationDegrees(45));
            }
            case ARC_HIGH, ARC_LOW, AMBER, CYAN -> pose.mulPose(Axis.ZP.rotationDegrees(180));
            default -> pose.mulPose(Axis.XP.rotationDegrees(80));
        }
    }
}
