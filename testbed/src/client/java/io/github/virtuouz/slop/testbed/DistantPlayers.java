package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Play both FigureClip drawings at the same fractional stage time. */
final class DistantPlayers {
    private static final FigureClip HURT = DistantHits.hurt(), BEAM = DistantHits.beam();
    private static final ModelPart MODEL =
            PlayerModel.createMesh(CubeDeformation.NONE, false).getRoot().bake(64, 64);
    private static final int LIGHT = LightTexture.FULL_BRIGHT;
    private static final PropMesh MOUTH = new PropMesh();

    static {
        MOUTH.box(0xfffffbe2, 0, 2, -3, 6, 2, 2);
        MOUTH.glow(0xfffff8db, 0, 2, -4, 10);
    }

    static void draw(WorldRenderContext context, float f) {
        actor(context, f, true);
        actor(context, f, false);
    }

    private static void pivot(PoseStack pose, Limb joint) {
        pose.pushPose();
        var at = joint.at();
        pose.translate(at.x / 16, at.y / 16, at.z / 16);
        pose.mulPose(joint.turn());
    }

    private static void actor(WorldRenderContext context, float f, boolean near) {
        var mark = DistantHits.mark(near ? DistantHits.RUNNER : DistantHits.KNIGHT, f);
        var joints = (near ? HURT : BEAM).pose(f);
        var pose = context.matrixStack();
        var offset = mark.feet().subtract(context.camera().getPosition());
        pose.pushPose();
        pose.translate(offset.x, offset.y, offset.z);
        pose.mulPose(Axis.YP.rotationDegrees(-mark.heading()));
        pose.scale(-.9375f, -.9375f, .9375f);
        var buffers = context.consumers();
        var out =
                buffers.getBuffer(
                        RenderType.entityCutoutNoCull(
                                PropMesh.texture(near ? "runner" : "knight")));
        boolean hit = near && f >= 791 && f < 817;
        for (String name :
                new String[] {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"}) {
            String key =
                    switch (name) {
                        case "body" -> "chest";
                        case "right_arm" -> "arm_r";
                        case "left_arm" -> "arm_l";
                        case "right_leg" -> "leg_r";
                        case "left_leg" -> "leg_l";
                        default -> name;
                    };
            var joint = joints.get(key);
            pivot(pose, joint);
            var part = MODEL.getChild(name);
            part.setPos(0, 0, 0);
            Bending.set(part, joint.bend());
            part.render(
                    pose,
                    out,
                    LIGHT,
                    hit
                            ? OverlayTexture.pack(0, OverlayTexture.RED_OVERLAY_V)
                            : OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pivot(pose, joints.get("blade_r"));
        (near ? PropModels.WAND : PropModels.SCYTHE).draw(pose, buffers, LIGHT);
        pose.popPose();
        if (near) {
            pivot(pose, joints.get("chest"));
            pose.translate(0, 0, .22);
            pose.scale(.94f, .85f, 1);
            pose.mulPose(Axis.XP.rotationDegrees(10 + 24 * Math.clamp((f - 881) / 12, 0f, 1f)));
            MODEL.getChild("cloak")
                    .render(
                            pose,
                            buffers.getBuffer(
                                    RenderType.entityCutoutNoCull(PropMesh.texture("mantle"))),
                            LIGHT,
                            hit
                                    ? OverlayTexture.pack(0, OverlayTexture.RED_OVERLAY_V)
                                    : OverlayTexture.NO_OVERLAY);
            pose.popPose();
            pivot(pose, joints.get("blade_l"));
            PropModels.ARC.draw(pose, buffers, LIGHT);
            pose.popPose();
        } else {
            pivot(pose, joints.get("head"));
            PropModels.MASK.draw(pose, buffers, LIGHT);
            pose.popPose();
            pivot(pose, joints.get("chest"));
            PropModels.MAIL.draw(pose, buffers, LIGHT);
            pose.popPose();
            float size = 1.3f + 1.2f * Math.clamp((f - 876) / 24, 0f, 1f);
            for (String jaw : new String[] {"west", "east"}) {
                pivot(pose, joints.get(jaw));
                pose.scale(size, size, size);
                PropModels.JAWS.draw(pose, buffers, LIGHT);
                if (f >= 897) MOUTH.draw(pose, buffers, LIGHT);
                pose.popPose();
            }
        }
        pose.popPose();
    }

    private DistantPlayers() {}
}
