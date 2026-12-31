package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** Coloured boxes in player pixels, with separate light sources for the film stand. */
final class PropMesh {
    private record Box(ModelPart.Cube shape, int tint) {}

    private record Glow(float x, float y, float z, float radius, int tint) {}

    private final List<Box> boxes = new ArrayList<>();
    private final List<Glow> glows = new ArrayList<>();

    static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(
                "slop_testbed", "textures/props/" + name + ".png");
    }

    void box(int rgb, double x, double y, double z, double width, double height, double depth) {
        var cube =
                new ModelPart.Cube(
                        0,
                        0,
                        (float) (x - width / 2),
                        (float) (y - height / 2),
                        (float) (z - depth / 2),
                        (float) width,
                        (float) height,
                        (float) depth,
                        0,
                        0,
                        0,
                        false,
                        64,
                        64,
                        EnumSet.allOf(Direction.class));
        boxes.add(new Box(cube, rgb));
    }

    void glow(int argb, double x, double y, double z, double radius) {
        glows.add(
                new Glow(
                        (float) x / 16, (float) y / 16, (float) z / 16, (float) radius / 16, argb));
    }

    void draw(PoseStack pose, MultiBufferSource buffers, int light) {
        var solid = buffers.getBuffer(RenderType.entityCutoutNoCull(texture("grain")));
        for (Box box : boxes) {
            box.shape.compile(
                    pose.last(),
                    solid,
                    box.tint < 0 ? LightTexture.FULL_BRIGHT : light,
                    OverlayTexture.NO_OVERLAY,
                    0xff000000 | box.tint);
        }
        if (glows.isEmpty()) return;
        // Positions are already in view space. Keep the falloff round even edge-on.
        var halo = buffers.getBuffer(RenderType.entityTranslucentEmissive(texture("halo")));
        for (Glow glow : glows) {
            Vector3f center =
                    pose.last().pose().transformPosition(new Vector3f(glow.x, glow.y, glow.z));
            for (int corner = 0; corner < 4; corner++) {
                int u = corner == 1 || corner == 2 ? 1 : 0;
                int v = corner < 2 ? 1 : 0;
                halo.addVertex(
                        center.x + (2 * u - 1) * glow.radius,
                        center.y + (1 - 2 * v) * glow.radius,
                        center.z + .045f,
                        glow.tint,
                        u,
                        v,
                        OverlayTexture.NO_OVERLAY,
                        LightTexture.FULL_BRIGHT,
                        0,
                        0,
                        1);
            }
        }
    }
}
