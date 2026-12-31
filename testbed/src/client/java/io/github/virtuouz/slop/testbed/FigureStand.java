package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * BossShots stand for a wide player with plain painted parts and a separate boot below each shin.
 */
final class FigureStand {
    private static final List<FigureClip> queued = new ArrayList<>();
    @Nullable private static FigureStand stand;
    @Nullable private FigureClip clip;
    private int start;
    private final ModelPart model;
    private final ResourceLocation white;

    private FigureStand(Minecraft game) {
        var mesh = PlayerModel.createMesh(CubeDeformation.NONE, false).getRoot();
        for (String side : new String[] {"right", "left"}) {
            mesh.addOrReplaceChild(
                    side + "_leg",
                    CubeListBuilder.create().addBox(-2, 0, -2, 4, 9, 4),
                    PartPose.ZERO);
        }
        mesh.addOrReplaceChild(
                "boot",
                CubeListBuilder.create().addBox(-2.1f, -.25f, -2.3f, 4.2f, 3.25f, 4.4f),
                PartPose.ZERO);
        mesh.addOrReplaceChild(
                "unit", CubeListBuilder.create().addBox(-.5f, -.5f, -.5f, 1, 1, 1), PartPose.ZERO);
        model = mesh.bake(64, 64);
        var image = new NativeImage(1, 1, false);
        image.setPixelRGBA(0, 0, -1);
        white = game.getTextureManager().register("figure", new DynamicTexture(image));
    }

    static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(Stage::drawOrbit);
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            Stage.figures(context);
            if (stand != null && stand.clip != null) {
                float tick =
                        Minecraft.getInstance().player.tickCount
                                - stand.start
                                + context.tickCounter().getGameTimeDeltaPartialTick(true);
                stand.draw(context, stand.clip, tick);
            }
        });
    }

    static boolean run(Minecraft game, String line) {
        if (!line.startsWith("figure ")) return false;
        if (stand == null) stand = new FigureStand(game);
        if (line.startsWith("figure stage ")) {
            queued.add(FigureClip.read(line.substring("figure stage ".length())));
            return true;
        }
        if (line.equals("figure off")) queued.clear();
        stand.clip = line.equals("figure off") ? null : FigureClip.read(line.substring(7));
        stand.start = game.player.tickCount;
        return true;
    }

    static List<FigureClip> take() {
        var cast = List.copyOf(queued);
        queued.clear();
        return cast;
    }

    static void paintFigure(WorldRenderContext context, FigureClip drawing, float tick) {
        if (stand != null) stand.draw(context, drawing, tick);
    }

    private void draw(WorldRenderContext context, FigureClip drawing, float tick) {
        var parts = drawing.pose(tick);
        var eye = context.camera().getPosition();
        var p = drawing.origin();
        var stack = context.matrixStack();
        stack.pushPose();
        stack.translate(p[0] - eye.x, p[1] - eye.y, p[2] - eye.z);
        stack.scale(.9375f, -.9375f, -.9375f);
        var out = context.consumers().getBuffer(RenderType.entitySolid(white));
        for (var entry : drawing.colors().entrySet()) {
            String name = entry.getKey();
            String part =
                    switch (name) {
                        case "chest" -> "body";
                        case "arm_r" -> "right_arm";
                        case "arm_l" -> "left_arm";
                        case "leg_r" -> "right_leg";
                        case "leg_l" -> "left_leg";
                        case "foot_r", "foot_l" -> "boot";
                        default -> name;
                    };
            var joint = parts.get(name);
            pivot(stack, joint);
            var skin = model.getChild(part);
            skin.setPos(0, 0, 0);
            Bending.set(skin, joint.bend());
            paint(stack, out, skin, entry.getValue());
        }
        for (var box : drawing.boxes()) {
            pivot(stack, parts.get(box.joint()));
            var c = box.center();
            stack.translate(c[0] / 16, c[1] / 16, c[2] / 16);
            var size = box.size();
            stack.scale(size[0], size[1], size[2]);
            paint(stack, out, model.getChild("unit"), box.color());
        }
        if (drawing.props() != null) {
            drawing.props()
                    .forEach((joint, name) -> {
                        var prop =
                                switch (name) {
                                    case "arc" -> PropModels.ARC;
                                    case "wand" -> PropModels.WAND;
                                    case "scythe" -> PropModels.SCYTHE;
                                    case "mask" -> PropModels.MASK;
                                    case "mail" -> PropModels.MAIL;
                                    case "jaws" -> PropModels.JAWS;
                                    default -> throw new IllegalArgumentException(name);
                                };
                        pivot(stack, parts.get(joint));
                        prop.draw(stack, context.consumers(), LightTexture.FULL_BRIGHT);
                        stack.popPose();
                    });
        }
        stack.popPose();
    }

    private static void pivot(PoseStack stack, Limb joint) {
        stack.pushPose();
        var v = joint.at();
        stack.translate(v.x / 16, v.y / 16, v.z / 16);
        stack.mulPose(joint.turn());
    }

    private static void paint(PoseStack stack, VertexConsumer out, ModelPart part, int color) {
        part.render(
                stack,
                out,
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                0xff000000 | color);
        stack.popPose();
    }
}
