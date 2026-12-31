package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Quaternionf;

/** Two wide player meshes sharing the S05 stage camera and fractional clock. */
final class WheelStand {
    private final ModelPart body =
            PlayerModel.createMesh(CubeDeformation.NONE, false).getRoot().bake(64, 64);
    private final PropMesh sash = new PropMesh();
    private final PropMesh palm = new PropMesh();

    private WheelStand() {
        sash.box(0x991539, 3, 10, 3, 1.5, 19, 1);
        sash.box(0xece8ff, 0, 6, 2.5, 5, 5, 1);
        sash.box(0x55bfea, -1, 6, 3, 2, 3, 1);
        sash.box(0xbd1238, 1, 5, 3, 2, 2, 1);
        for (int i = -1; i <= 1; i++) palm.box(0x918aba, i * 1.3, 0, 0, 1, 1, 2.6 - i * .4);
    }

    static void register() {
        var stand = new WheelStand();
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            double t = Stage.timeFor("s05");
            if (t >= 0) stand.draw(context, (float) (419 + t * 1.5));
        });
    }

    private void draw(WorldRenderContext context, float frame) {
        var stack = context.matrixStack();
        var buffers = context.consumers();
        var eye = context.camera().getPosition();
        var shot = new VerticalWheel(frame).sample();
        stack.pushPose();
        stack.translate(-eye.x, -60 - eye.y, -eye.z);
        float scale = 16 * VerticalWheel.PIXEL;
        stack.scale(scale, -scale, -scale);
        player(stack, buffers, shot.lead(), false);
        prop(stack, buffers, shot.lead().chest(), sash);
        prop(stack, buffers, shot.cyan(), PropModels.ARC);
        prop(stack, buffers, shot.twin(), PropModels.ARC);
        prop(stack, buffers, shot.warm(), PropModels.WAND);
        player(stack, buffers, shot.knight(), true);
        prop(stack, buffers, shot.knight().chest(), PropModels.MAIL);
        prop(stack, buffers, shot.knight().head(), PropModels.MASK);
        for (int side : new int[] {-1, 1}) {
            double phase = side + frame * .13;
            stack.pushPose();
            stack.translate(side * 1.36, -3.1 + .14 * Math.sin(phase), 6 + .17 * Math.cos(phase));
            stack.mulPose(
                    new Quaternionf()
                            .rotateY(
                                    (float)
                                            (.46 * Math.clamp((frame - 445) / 10, 0, 1)
                                                    - side * .18))
                            .rotateZ((float) Math.sin(phase) * .12f));
            stack.scale(1.24f, 1.24f, 1.24f);
            PropModels.JAWS.draw(stack, buffers, LightTexture.FULL_BRIGHT);
            stack.popPose();
        }
        var arm = shot.knight().right();
        float open = Math.clamp(Math.min(frame - 441, 476 - frame) / 3f, 0f, 1f);
        if (open > 0) {
            pivot(stack, arm);
            Bending.follow(body.getChild("right_arm"), stack);
            stack.translate(-1f / 16, 11f / 16, -2f / 16);
            stack.scale(1, 1, open);
            palm.draw(stack, buffers, LightTexture.FULL_BRIGHT);
            stack.popPose();
        }
        pivot(stack, shot.hook());
        float radius = 1 + .27f * open;
        stack.scale(radius, radius, radius);
        PropModels.SCYTHE.draw(stack, buffers, LightTexture.FULL_BRIGHT);
        stack.popPose();
        stack.popPose();
    }

    private void player(
            PoseStack stack, MultiBufferSource buffers, VerticalWheel.Player p, boolean knight) {
        var skin = RenderType.entityCutoutNoCull(PropMesh.texture(knight ? "knight" : "runner"));
        part(stack, buffers, skin, "body", p.chest());
        part(stack, buffers, skin, "head", p.head());
        part(stack, buffers, skin, "right_arm", p.right());
        part(stack, buffers, skin, "left_arm", p.left());
        part(stack, buffers, skin, "right_leg", p.front());
        part(stack, buffers, skin, "left_leg", p.rear());
    }

    private void part(
            PoseStack stack, MultiBufferSource buffers, RenderType skin, String name, Limb joint) {
        pivot(stack, joint);
        var part = body.getChild(name);
        part.setPos(0, 0, 0);
        Bending.set(part, joint.bend());
        part.render(
                stack,
                buffers.getBuffer(skin),
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }

    private static void prop(
            PoseStack stack, MultiBufferSource buffers, Limb joint, PropMesh prop) {
        pivot(stack, joint);
        prop.draw(stack, buffers, LightTexture.FULL_BRIGHT);
        stack.popPose();
    }

    private static void pivot(PoseStack stack, Limb joint) {
        stack.pushPose();
        var at = joint.at();
        stack.translate(at.x / 16, at.y / 16, at.z / 16);
        stack.mulPose(joint.turn());
    }
}
