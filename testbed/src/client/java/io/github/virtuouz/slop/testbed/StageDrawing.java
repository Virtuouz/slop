package io.github.virtuouz.slop.testbed;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Player drawing with film props and optional guides for checking overlapping cuts. */
record StageDrawing(FigureClip clip, Map<String, Prop> props, List<Guide> guides) {
    enum Prop {
        ARC(PropModels.ARC),
        SCYTHE(PropModels.SCYTHE),
        MASK(PropModels.MASK),
        MAIL(PropModels.MAIL),
        JAWS(PropModels.JAWS),
        WAND(PropModels.WAND);

        final PropMesh mesh;

        Prop(PropMesh mesh) {
            this.mesh = mesh;
        }
    }

    record Guide(String joint, float start, float peak, float end, float length, int color) {}

    static StageDrawing read(String json) {
        Gson gson = new Gson();
        var data = gson.fromJson(json, JsonObject.class);
        var clip = FigureClip.read(data.remove("clip").toString());
        var settings = gson.fromJson(data, StageDrawing.class);
        return new StageDrawing(clip, settings.props, settings.guides);
    }

    void draw(
            WorldRenderContext context,
            Map<String, Limb> parts,
            float tick,
            ResourceLocation white,
            boolean preview) {
        var stack = context.matrixStack();
        props.forEach((name, prop) -> {
            FigureStand.pivot(stack, parts.get(name));
            prop.mesh.draw(stack, context.consumers(), LightTexture.FULL_BRIGHT);
            stack.popPose();
        });
        if (!preview) return;
        for (Guide guide : guides) {
            if (tick <= guide.start || tick >= guide.end) continue;
            var out = context.consumers().getBuffer(RenderType.entityTranslucentEmissive(white));
            drawGuide(stack.last().pose(), out, tick, guide);
        }
    }

    // Follow the packed socket even at sub-frame speeds. Hold the swept plane until expiry.
    private void drawGuide(Matrix4f matrix, VertexConsumer out, float tick, Guide g) {
        float fade = Math.min(1, (g.end - tick) / (g.end - g.peak));
        float brightness = (float) Math.sqrt(fade);
        float span = Math.min(g.peak, tick) - g.start;
        Limb a = clip.pose(g.start).get(g.joint);
        for (int i = 1; i <= 24; i++) {
            Limb b = clip.pose(g.start + span * i / 24).get(g.joint);
            float tip = g.length;
            float rim = tip - 1.15f * brightness;
            strip(
                    matrix,
                    out,
                    a,
                    b,
                    rim - 12 * brightness,
                    rim,
                    ((int) (158 * brightness) << 24) | g.color);
            strip(matrix, out, a, b, rim, tip, ((int) (255 * brightness) << 24) | 0xe6fdff);
            strip(
                    matrix,
                    out,
                    a,
                    b,
                    rim - 1.3f,
                    rim - .8f,
                    ((int) (175 * brightness) << 24) | 0xb7bfff);
            a = b;
        }
    }

    private static void strip(
            Matrix4f matrix,
            VertexConsumer out,
            Limb a,
            Limb b,
            float inner,
            float outer,
            int color) {
        vertex(matrix, out, a, inner, color);
        vertex(matrix, out, a, outer, color);
        vertex(matrix, out, b, outer, color);
        vertex(matrix, out, b, inner, color);
    }

    private static void vertex(
            Matrix4f matrix, VertexConsumer out, Limb socket, float z, int color) {
        var p = matrix.transformPosition(socket.point(new Vector3f(0, 0, z)).div(16));
        out.addVertex(
                p.x,
                p.y,
                p.z,
                color,
                0,
                0,
                OverlayTexture.NO_OVERLAY,
                LightTexture.FULL_BRIGHT,
                0,
                0,
                1);
    }
}
