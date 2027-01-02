package io.github.virtuouz.slop.core.client.look;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Solid color or a pixel sheet in world space, in AFTER_ENTITIES. Join successive sections for a
 * bent or tapering shape. Colors are RGB. Finish drawing before asking the buffers for another
 * render type.
 */
public final class Facets {
    private final MultiBufferSource buffers;
    private VertexConsumer buffer;
    private int opacity = 255;

    public void opacity(int alpha) {
        opacity = Math.clamp(alpha, 0, 255);
    }

    private double pixelU;
    private double pixelV;
    private final PoseStack.Pose pose;
    private final Vec3 eye;

    public Facets(WorldRenderContext context) {
        this(context.consumers(), context.matrixStack().last(), context.camera().getPosition());
    }

    /** With a pose of your own. Positions are relative to eye before the pose is applied. */
    public Facets(MultiBufferSource buffers, PoseStack.Pose pose, Vec3 eye) {
        this.buffers = buffers;
        this.pose = pose;
        this.eye = eye;
    }

    public Vec3 eye() {
        return eye;
    }

    /** A rectangle in pixels. Keep the upper left pixel white for solid colors. */
    public record Patch(double u, double v, double width, double height) {
        private static final Patch WHITE = new Patch(.5, .5, 0, 0);

        /** Take a strip for the next part of a curved surface. */
        public Patch slice(double start, double end) {
            return new Patch(u, v + start * height, width, (end - start) * height);
        }
    }

    /** Select a cutout sheet. Its pixels multiply the face shade. */
    public void texture(ResourceLocation file, int width, int height) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("Empty texture");
        pixelU = 1.0 / width;
        pixelV = 1.0 / height;
        buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(file));
    }

    private void vertex(Vec3 point, int rgb, double u, double v) {
        if (buffer == null) buffer = buffers.getBuffer(RenderType.debugQuads());
        buffer.addVertex(
                        pose,
                        (float) (point.x - eye.x),
                        (float) (point.y - eye.y),
                        (float) (point.z - eye.z))
                .setColor((opacity << 24) | rgb);
        if (pixelU != 0) {
            buffer.setUv((float) (u * pixelU), (float) (v * pixelV))
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT)
                    .setNormal(0, 1, 0);
        }
    }

    public void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb) {
        face(a, b, c, d, rgb, Patch.WHITE);
    }

    public void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, Patch p) {
        vertex(a, rgb, p.u, p.v);
        vertex(b, rgb, p.u + p.width, p.v);
        vertex(c, rgb, p.u + p.width, p.v + p.height);
        vertex(d, rgb, p.u, p.v + p.height);
    }

    /** A rectangle, given its center and the two half edges. */
    public record Section(Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        public Section(Vec3 center, Vec3 across, Vec3 deep) {
            this(
                    center.subtract(across).subtract(deep),
                    center.add(across).subtract(deep),
                    center.add(across).add(deep),
                    center.subtract(across).add(deep));
        }
    }

    public void cap(Section end, int color) {
        cap(end, color, Patch.WHITE);
    }

    public void cap(Section end, int color, Patch patch) {
        face(end.a, end.b, end.c, end.d, color, patch);
    }

    public void join(Section from, Section to, int rgb) {
        join(from, to, rgb, Patch.WHITE);
    }

    public void join(Section from, Section to, int rgb, Patch patch) {
        face(from.a, from.b, to.b, to.a, rgb, patch);
        face(from.b, from.c, to.c, to.b, shade(rgb, 0.67), patch);
        face(from.c, from.d, to.d, to.c, shade(rgb, 0.91), patch);
        face(from.d, from.a, to.a, to.d, shade(rgb, 0.49), patch);
    }

    /** A square shaft with a half width at each end. Zero makes a point. */
    public void shaft(Vec3 from, Vec3 to, double start, double end, int rgb) {
        shaft(from, to, start, end, rgb, Patch.WHITE);
    }

    public void shaft(Vec3 from, Vec3 to, double start, double end, int rgb, Patch patch) {
        Vec3 along = to.subtract(from).normalize();
        Vec3 across =
                Math.abs(along.y) > 0.95
                        ? new Vec3(1, 0, 0)
                        : new Vec3(along.z, 0, -along.x).normalize();
        Vec3 deep = across.cross(along).normalize();
        across = along.cross(deep);
        Section a = new Section(from, across.scale(start), deep.scale(start));
        Section b = new Section(to, across.scale(end), deep.scale(end));
        join(a, b, rgb, patch);
        if (start > 0) cap(a, shade(rgb, 0.55), patch == Patch.WHITE ? patch : patch.slice(0, .25));
        if (end > 0) cap(b, rgb, patch == Patch.WHITE ? patch : patch.slice(.75, 1));
    }

    /** Brightness between zero and one. */
    public static int shade(int rgb, double brightness) {
        double f = Math.clamp(brightness, 0, 1);
        return ((int) (((rgb >> 16) & 255) * f) << 16)
                | ((int) (((rgb >> 8) & 255) * f) << 8)
                | (int) ((rgb & 255) * f);
    }
}
