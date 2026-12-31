package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** The figure stand's player skeleton dressed for the vault. */
final class VaultTake {
    private final VaultDrawing paths = VaultDrawing.load();
    private final FigureClip runner = VaultDrawing.figure(paths.slip());
    private final FigureClip knight = VaultDrawing.figure(paths.orbit());
    private final PlayerModel<AbstractClientPlayer> model =
            new PlayerModel<>(
                    PlayerModel.createMesh(CubeDeformation.NONE, false).getRoot().bake(64, 64),
                    false);

    void draw(WorldRenderContext context, float f) {
        var stack = context.matrixStack();
        var eye = context.camera().getPosition();
        stack.pushPose();
        stack.translate(-eye.x, -60 - eye.y, -eye.z);
        player(context, paths.escape(f), runner, f);
        player(context, VaultDrawing.sample(paths.knight(), f), knight, f);
        loose(context, VaultDrawing.sample(paths.pole(), f), PropModels.SCYTHE, 1.32f);
        loose(context, VaultDrawing.sample(paths.nearJaw(), f), PropModels.JAWS, 1.15f);
        loose(context, VaultDrawing.sample(paths.farJaw(), f), PropModels.JAWS, 1.15f);
        stack.popPose();
    }

    private static void loose(WorldRenderContext context, float[] key, PropMesh mesh, float scale) {
        var stack = context.matrixStack();
        stack.pushPose();
        stack.translate(key[1], key[2], key[3]);
        stack.mulPose(VaultDrawing.turn(key[4], key[5], key[6]));
        stack.scale(scale, scale, scale);
        mesh.draw(stack, context.consumers(), LightTexture.FULL_BRIGHT);
        stack.popPose();
    }

    private void player(WorldRenderContext context, float[] root, FigureClip clip, float f) {
        boolean lead = clip == runner;
        var parts = clip.pose(f);
        var stack = context.matrixStack();
        stack.pushPose();
        stack.translate(root[1], root[2], root[3]);
        stack.mulPose(VaultDrawing.turn(root[4], 0, 0));
        stack.scale(-.9375f, -.9375f, .9375f);
        var out =
                context.consumers()
                        .getBuffer(
                                RenderType.entityCutoutNoCull(
                                        PropMesh.texture(lead ? "runner" : "knight")));
        for (String name : new String[] {"head", "chest", "arm_r", "arm_l", "leg_r", "leg_l"}) {
            var part =
                    switch (name) {
                        case "head" -> model.head;
                        case "chest" -> model.body;
                        case "arm_r" -> model.rightArm;
                        case "arm_l" -> model.leftArm;
                        case "leg_r" -> model.rightLeg;
                        default -> model.leftLeg;
                    };
            var limb = parts.get(name);
            pivot(stack, limb);
            part.setPos(0, 0, 0);
            Bending.set(part, limb.bend());
            part.render(
                    stack,
                    out,
                    LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY,
                    lead ? 0xffc4b8ff : 0xff716290);
            stack.popPose();
        }
        if (lead) {
            pivot(stack, parts.get("chest"));
            stack.translate(0, 0, .155);
            stack.mulPose(VaultDrawing.turn(180, -12, 0));
            model.renderCloak(
                    stack,
                    context.consumers()
                            .getBuffer(RenderType.entitySolid(PropMesh.texture("mantle"))),
                    LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY);
            stack.popPose();
            mount(context, parts.get("blade_r"), PropModels.ARC);
            mount(context, parts.get("blade_l"), PropModels.ARC);
            mount(context, parts.get("chest"), PropModels.WAND);
        } else {
            mount(context, parts.get("head"), PropModels.MASK);
            mount(context, parts.get("chest"), PropModels.MAIL);
        }
        stack.popPose();
    }

    private static void mount(WorldRenderContext context, Limb limb, PropMesh mesh) {
        var stack = context.matrixStack();
        pivot(stack, limb);
        if (mesh == PropModels.WAND) {
            stack.translate(.26, .47, .24);
            stack.mulPose(VaultDrawing.turn(0, 77, -12));
        }
        mesh.draw(stack, context.consumers(), LightTexture.FULL_BRIGHT);
        stack.popPose();
    }

    private static void pivot(PoseStack stack, Limb limb) {
        stack.pushPose();
        var p = limb.at();
        stack.translate(p.x / 16, p.y / 16, p.z / 16);
        stack.mulPose(limb.turn());
    }
}
