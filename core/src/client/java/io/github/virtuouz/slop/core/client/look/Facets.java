package io.github.virtuouz.slop.core.client.look;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;

/**
 * Solid color in world space, in AFTER_ENTITIES. Join successive sections for a bent or tapering
 * shape. Colors are RGB. Finish drawing before asking the buffers for another render type.
 */
public final class Facets {
    private final VertexConsumer buffer;
    private final PoseStack.Pose pose;
    private final Vec3 eye;

    public Facets(WorldRenderContext context) {
        this(context.consumers(), context.matrixStack().last(), context.camera().getPosition());
    }

    /** With a pose of your own. Positions are relative to eye before the pose is applied. */
    public Facets(MultiBufferSource buffers, PoseStack.Pose pose, Vec3 eye) {
        buffer = buffers.getBuffer(RenderType.debugQuads());
        this.pose = pose;
        this.eye = eye;
    }

    public Vec3 eye() {
        return eye;
    }

    private void vertex(Vec3 point, int rgb) {
        buffer.addVertex(
                        pose,
                        (float) (point.x - eye.x),
                        (float) (point.y - eye.y),
                        (float) (point.z - eye.z))
                .setColor(0xff000000 | rgb);
    }

    public void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb) {
        vertex(a, rgb);
        vertex(b, rgb);
        vertex(c, rgb);
        vertex(d, rgb);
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
        face(end.a, end.b, end.c, end.d, color);
    }

    public void join(Section from, Section to, int rgb) {
        face(from.a, from.b, to.b, to.a, rgb);
        face(from.b, from.c, to.c, to.b, shade(rgb, 0.67));
        face(from.c, from.d, to.d, to.c, shade(rgb, 0.91));
        face(from.d, from.a, to.a, to.d, shade(rgb, 0.49));
    }

    /** A square shaft with a half width at each end. Zero makes a point. */
    public void shaft(Vec3 from, Vec3 to, double start, double end, int rgb) {
        Vec3 along = to.subtract(from).normalize();
        Vec3 across =
                Math.abs(along.y) > 0.95
                        ? new Vec3(1, 0, 0)
                        : new Vec3(along.z, 0, -along.x).normalize();
        Vec3 deep = across.cross(along).normalize();
        across = along.cross(deep);
        Section a = new Section(from, across.scale(start), deep.scale(start));
        Section b = new Section(to, across.scale(end), deep.scale(end));
        join(a, b, rgb);
        if (start > 0) cap(a, shade(rgb, 0.55));
        if (end > 0) cap(b, rgb);
    }

    /** Brightness between zero and one. */
    public static int shade(int rgb, double brightness) {
        double f = Math.clamp(brightness, 0, 1);
        return ((int) (((rgb >> 16) & 255) * f) << 16)
                | ((int) (((rgb >> 8) & 255) * f) << 8)
                | (int) ((rgb & 255) * f);
    }
}
