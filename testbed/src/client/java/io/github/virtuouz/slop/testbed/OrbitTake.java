package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Two player meshes on the figure stand, sampled from the stage clock. */
final class OrbitTake {
    private final Orbit drawing = Orbit.load();
    private final FigureClip runner = Orbit.pack(drawing.runner());
    private final FigureClip knight = Orbit.pack(drawing.knight());
    private final ModelPart model =
            PlayerModel.createMesh(CubeDeformation.NONE, false).getRoot().bake(64, 64);
    private static final Map<String, String> PARTS =
            Map.of(
                    "head",
                    "head",
                    "chest",
                    "body",
                    "arm_r",
                    "right_arm",
                    "arm_l",
                    "left_arm",
                    "leg_r",
                    "right_leg",
                    "leg_l",
                    "left_leg");

    void draw(WorldRenderContext context, int frame) {
        var stack = context.matrixStack();
        var eye = context.camera().getPosition();
        stack.pushPose();
        stack.translate(.5 - eye.x, 80 - eye.y, .5 - eye.z);
        player(context, frame, false, -1, Orbit.sample(drawing.runner(), frame));
        Vector3f hand = player(context, frame, true, -1, Orbit.sample(drawing.knight(), frame));
        for (int[] cue : drawing.remnants()) {
            if (frame >= cue[0] && frame < cue[1]) {
                player(
                        context,
                        cue[2],
                        false,
                        (float) (frame - cue[0]) / (cue[1] - cue[0]),
                        drawing.remnant(cue, frame));
            }
        }
        var pole = Orbit.sample(drawing.pole(), frame);
        var grip = new Vector3f(pole[1], pole[2], pole[3]).lerp(hand, pole[8]);
        stack.pushPose();
        stack.translate(grip.x, grip.y, grip.z);
        stack.mulPose(
                new Quaternionf()
                        .rotationY(Orbit.rad(pole[5]))
                        .rotateZ(Orbit.rad(pole[4] - 90))
                        .rotateY(Orbit.rad(pole[6])));
        stack.scale(pole[7], pole[7], pole[7]);
        PropModels.SCYTHE.draw(stack, context.consumers(), LightTexture.FULL_BRIGHT);
        if (frame < 204) {
            stack.mulPose(Axis.XP.rotationDegrees(180));
            PropModels.JAWS.draw(stack, context.consumers(), LightTexture.FULL_BRIGHT);
        }
        stack.popPose();
        var jaws = Orbit.sample(drawing.jaws(), frame);
        for (int i : new int[] {1, 5}) {
            stack.pushPose();
            stack.translate(jaws[i], jaws[i + 1], jaws[i + 2]);
            stack.mulPose(Axis.YP.rotationDegrees(jaws[i + 3]));
            stack.mulPose(Axis.XP.rotationDegrees((float) Math.sin(frame * .18 + i) * 12));
            stack.scale(1.25f, -1.25f, -1.25f);
            PropModels.JAWS.draw(stack, context.consumers(), LightTexture.FULL_BRIGHT);
            stack.popPose();
        }
        stack.popPose();
    }

    private Vector3f player(
            WorldRenderContext context, int frame, boolean boss, float fade, float[] root) {
        var p = context.matrixStack();
        var pose = (boss ? knight : runner).pose(frame);
        var turn = Axis.YP.rotationDegrees(180 - root[4]);
        p.pushPose();
        p.translate(root[1], root[2], root[3]);
        p.mulPose(turn);
        p.scale(-.9375f, -.9375f, .9375f);
        var texture = PropMesh.texture(boss ? "knight" : "runner");
        int color = -1;
        var layer = RenderType.entityCutoutNoCull(texture);
        if (fade >= 0) {
            int alpha = (int) (215 * Math.min(1, (1 - fade) * 2.1));
            color = alpha << 24 | (fade < .16f ? 0x110d21 : 0xffecff);
            layer = RenderType.entityTranslucent(PropMesh.texture("grain"));
        }
        var out = context.consumers().getBuffer(layer);
        for (var entry : PARTS.entrySet()) {
            var joint = pose.get(entry.getKey());
            var part = model.getChild(entry.getValue());
            part.setPos(0, 0, 0);
            Bending.set(part, joint.bend());
            pivot(p, joint);
            part.render(p, out, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
            p.popPose();
        }
        if (boss) {
            pivot(p, pose.get("head"));
            PropModels.MASK.draw(p, context.consumers(), LightTexture.FULL_BRIGHT);
            p.popPose();
            pivot(p, pose.get("chest"));
            PropModels.MAIL.draw(p, context.consumers(), LightTexture.FULL_BRIGHT);
            p.popPose();
        } else if (fade < 0) {
            pivot(p, pose.get("chest"));
            p.translate(0, 0, .155);
            p.mulPose(Axis.YP.rotationDegrees(180));
            p.mulPose(Axis.XP.rotationDegrees(-12 - root[6] * .6f));
            model.getChild("cloak")
                    .render(
                            p,
                            context.consumers()
                                    .getBuffer(
                                            RenderType.entityCutoutNoCull(
                                                    PropMesh.texture("mantle"))),
                            LightTexture.FULL_BRIGHT,
                            OverlayTexture.NO_OVERLAY);
            p.popPose();
            for (String name : new String[] {"blade_r", "blade_l"}) {
                pivot(p, pose.get(name));
                PropModels.ARC.draw(p, context.consumers(), LightTexture.FULL_BRIGHT);
                p.popPose();
            }
            pivot(p, pose.get("chest"));
            p.translate(-.25, .625, .1875);
            p.mulPose(Axis.ZP.rotationDegrees(12));
            p.mulPose(Axis.XP.rotationDegrees(77));
            PropModels.WAND.draw(p, context.consumers(), LightTexture.FULL_BRIGHT);
            p.popPose();
        }
        p.popPose();
        var grip =
                new Vector3f(pose.get("hand_r").at()).mul(-.9375f / 16, -.9375f / 16, .9375f / 16);
        return turn.transform(grip).add(root[1], root[2], root[3]);
    }

    private static void pivot(PoseStack p, Limb joint) {
        p.pushPose();
        var at = joint.at();
        p.translate(at.x / 16, at.y / 16, at.z / 16);
        p.mulPose(joint.turn());
    }
}
