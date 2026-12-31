package io.github.virtuouz.slop.testbed;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

    private record Role(String skin, FigureClip clip) {}

    private record Timed(FigureClip clip, float from, float until) {}

    private final List<Timed> timed = new ArrayList<>();
    private final PropMesh spark = new PropMesh();
    private final List<Role> cast = new ArrayList<>();
    @Nullable private FigureClip clip;
    private final List<StageDrawing> drawings = new ArrayList<>();
    private int start;
    private boolean guides;
    private final ModelPart model;
    final ResourceLocation white;

    private FigureStand(Minecraft game) {
        spark.glow(0xbaffa85d, 0, 0, 0, 10);
        spark.glow(0xffffefbe, 0, 0, 0, 4);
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
            int frame = Stage.frameFor("s06");
            if (frame >= 0) {
                if (stand == null) stand = new FigureStand(Minecraft.getInstance());
                SuspensionStand.draw(context, frame + 495);
            }
            if (Stage.frameFor("s08") >= 0) {
                if (stand == null) stand = new FigureStand(Minecraft.getInstance());
                FlurryStand.draw(context, stand, (float) (681 + Stage.timeFor("s08") * 1.5));
            }
            int escape = Stage.frameFor("s22");
            if (escape >= 0) {
                if (stand == null) stand = new FigureStand(Minecraft.getInstance());
                BeamEscapeStand.draw(context, stand, escape + 2014);
            }
            int recovery = Stage.frameFor("s23");
            if (recovery >= 0) BeamRecoveryStand.draw(context, recovery + 2085);
            Stage.figures(context);
            if (stand == null) return;
            if (stand.clip != null) {
                float tick =
                        Minecraft.getInstance().player.tickCount
                                - stand.start
                                + context.tickCounter().getGameTimeDeltaPartialTick(true);
                stand.draw(context, stand.clip, tick, null, null);
            }
            if (Stage.busy()) {
                float t = Stage.sceneTick();
                for (Timed entry : stand.timed)
                    if (t >= entry.from && t < entry.until)
                        stand.draw(context, entry.clip, t, null, null, true);
                for (Role role : stand.cast)
                    stand.draw(context, role.clip(), Stage.sceneTick(), null, role.skin());
                for (var drawing : stand.drawings)
                    stand.draw(context, drawing.clip(), Stage.sceneTick(), drawing, null);
            }
        });
    }

    static void clearCast() {
        if (stand != null) stand.cast.clear();
    }

    static boolean run(Minecraft game, String line) {
        if (line.startsWith("stagefigure ")) {
            if (stand == null) stand = new FigureStand(game);
            String[] args = line.split(" ", 3);
            var figure = FigureClip.read(args[2]);
            // Older costumed takes use the mount name to select the prop.
            if (figure.props() == null) {
                var props = new LinkedHashMap<String, String>();
                for (String joint : figure.parents().keySet()) {
                    switch (joint) {
                        case "arc_r", "arc_l" -> props.put(joint, "arc");
                        case "jaw_r", "jaw_l" -> props.put(joint, "jaws");
                        case "scythe", "mask", "mail", "wand" -> props.put(joint, joint);
                        default -> {}
                    }
                }
                figure = figure.withProps(props);
            }
            stand.cast.add(new Role(args[1], figure));
            return true;
        }
        if (!line.startsWith("figure ")) return false;
        if (stand == null) stand = new FigureStand(game);
        if (line.startsWith("figure stage ")) {
            String json = line.substring("figure stage ".length());
            var value = JsonParser.parseString(json);
            // Arrays replace the timed ensemble. Individual clips retain their queue semantics.
            if (value.isJsonArray()) {
                stand.clip = null;
                stand.timed.clear();
                for (var element : value.getAsJsonArray()) {
                    var entry = element.getAsJsonObject();
                    var clip = entry.getAsJsonObject("clip");
                    if (entry.has("props")) clip.add("props", entry.get("props"));
                    stand.timed.add(
                            new Timed(
                                    FigureClip.read(clip.toString()),
                                    entry.get("from").getAsFloat(),
                                    entry.get("until").getAsFloat()));
                }
            } else if (value.getAsJsonObject().has("clip")) {
                stand.drawings.add(StageDrawing.read(json));
            } else {
                queued.add(FigureClip.read(json));
            }
            return true;
        }
        if (line.equals("figure guides")) {
            stand.guides = true;
            return true;
        }
        stand.guides = false;
        stand.drawings.clear();
        stand.timed.clear();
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
        if (stand == null) stand = new FigureStand(Minecraft.getInstance());
        stand.draw(context, drawing, tick, null, null);
    }

    private void draw(
            WorldRenderContext context,
            FigureClip drawing,
            float tick,
            @Nullable StageDrawing staged,
            @Nullable String costume) {
        draw(context, drawing, tick, staged, costume, false);
    }

    private void draw(
            WorldRenderContext context,
            FigureClip drawing,
            float tick,
            @Nullable StageDrawing staged,
            @Nullable String costume,
            boolean emissiveGuides) {
        var parts = drawing.pose(tick);
        var eye = context.camera().getPosition();
        var p = drawing.origin();
        var stack = context.matrixStack();
        stack.pushPose();
        stack.translate(p[0] - eye.x, p[1] - eye.y, p[2] - eye.z);
        stack.scale(.9375f, -.9375f, -.9375f);
        if (drawing.remnants() != null) {
            for (var mark : drawing.remnants()) {
                int tint = mark.tint(tick);
                if (tint == 0) continue;
                var frozen = drawing.pose(mark.sample());
                var ghost =
                        context.consumers().getBuffer(RenderType.entityTranslucentEmissive(white));
                for (String name : drawing.colors().keySet()) {
                    var joint = frozen.get(name);
                    pivot(stack, joint);
                    var skin = model.getChild(partName(name));
                    skin.setPos(0, 0, 0);
                    Bending.set(skin, joint.bend());
                    skin.render(
                            stack,
                            ghost,
                            LightTexture.FULL_BRIGHT,
                            OverlayTexture.NO_OVERLAY,
                            tint);
                    stack.popPose();
                }
            }
        }
        body(context, parts, drawing.colors(), costume);
        for (var box : drawing.boxes()) {
            pivot(stack, parts.get(box.joint()));
            var c = box.center();
            stack.translate(c[0] / 16, c[1] / 16, c[2] / 16);
            var size = box.size();
            stack.scale(size[0], size[1], size[2]);
            var layer =
                    emissiveGuides && box.color() < 0
                            ? RenderType.eyes(white)
                            : RenderType.entitySolid(white);
            paint(stack, context.consumers().getBuffer(layer), model.getChild("unit"), box.color());
        }
        if (drawing.props() != null) {
            drawing.props()
                    .forEach((joint, name) -> {
                        var prop =
                                switch (name) {
                                    case "spark" -> spark;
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
        if (staged != null) staged.draw(context, parts, tick, white, guides);
        stack.popPose();
    }

    void body(WorldRenderContext context, Map<String, Limb> parts, Map<String, Integer> colors) {
        body(context, parts, colors, null);
    }

    private void body(
            WorldRenderContext context,
            Map<String, Limb> parts,
            Map<String, Integer> colors,
            @Nullable String costume) {
        var stack = context.matrixStack();
        for (var entry : colors.entrySet()) {
            String name = entry.getKey();
            var joint = parts.get(name);
            pivot(stack, joint);
            String part = partName(name);
            var skin = model.getChild(part);
            skin.setPos(0, 0, 0);
            Bending.set(skin, joint.bend());
            boolean textured = costume != null && !name.startsWith("leg_") && !part.equals("boot");
            var surface =
                    textured
                            ? context.consumers()
                                    .getBuffer(RenderType.entitySolid(PropMesh.texture(costume)))
                            : context.consumers().getBuffer(RenderType.entitySolid(white));
            paint(stack, surface, skin, entry.getValue());
        }
    }

    static void pivot(PoseStack stack, Limb joint) {
        stack.pushPose();
        var v = joint.at();
        stack.translate(v.x / 16, v.y / 16, v.z / 16);
        stack.mulPose(joint.turn());
    }

    private static String partName(String name) {
        return switch (name) {
            case "chest" -> "body";
            case "arm_r" -> "right_arm";
            case "arm_l" -> "left_arm";
            case "leg_r" -> "right_leg";
            case "leg_l" -> "left_leg";
            case "foot_r", "foot_l" -> "boot";
            default -> name;
        };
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
