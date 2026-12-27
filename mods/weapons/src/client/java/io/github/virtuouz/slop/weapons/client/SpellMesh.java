package io.github.virtuouz.slop.weapons.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;

/** Flat facets, in world coordinates until the last step. No light or screen overlay. */
final class SpellMesh implements AutoCloseable {
    static final Vec3 UP = new Vec3(0, 1, 0);
    final Vec3 camera;
    private final BufferBuilder out;
    private final double brightness;
    final int detail;

    SpellMesh(WorldRenderContext context) {
        var options = Minecraft.getInstance().options;
        brightness = options.hideLightningFlash().get() ? 0.52 : 1;
        detail =
                options.particles().get() == ParticleStatus.ALL
                        ? 3
                        : options.particles().get() == ParticleStatus.DECREASED ? 2 : 1;
        camera = context.camera().getPosition();
        var view = RenderSystem.getModelViewStack();
        view.pushMatrix().set(context.positionMatrix());
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        out =
                Tesselator.getInstance()
                        .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    }

    void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, double alpha) {
        int rgba = color | (int) (255 * brightness * Math.clamp(alpha, 0, 1)) << 24;
        vertex(a, rgba);
        vertex(b, rgba);
        vertex(c, rgba);
        vertex(d, rgba);
    }

    private void vertex(Vec3 p, int color) {
        Vec3 v = p.subtract(camera);
        out.addVertex((float) v.x, (float) v.y, (float) v.z).setColor(color);
    }

    /** A tapered wake fades out on both edges. */
    void wake(Vec3 from, Vec3 to, double width, int color, double alpha) {
        Vec3 eye = camera.subtract(to);
        double fade = Math.clamp((eye.length() - 0.85) * 1.6, 0, 1);
        if (fade <= 0 || from.distanceToSqr(camera) < 0.5) return;
        Vec3 span = to.subtract(from).cross(eye).normalize().scale(width);
        int middle = color | (int) (255 * brightness * fade * alpha) << 24;
        for (int sign = -1; sign <= 1; sign += 2) {
            vertex(from, color);
            vertex(to, middle);
            vertex(to.add(span.scale(sign)), color);
            vertex(from.add(span.scale(sign * 0.15)), color);
        }
    }

    /** Two colors meet along the ridge of a pointed crystal. */
    void crystal(
            Vec3 at, Vec3 axis, double length, double width, int dark, int light, double alpha) {
        Vec3 eye = camera.subtract(at);
        double distance = eye.length();
        if (distance < 0.75) return;
        double fade = alpha * Math.min(1, (distance - 0.75) * 2);
        Vec3 span = axis.cross(eye).normalize().scale(width);
        Vec3 tip = at.add(axis.scale(length));
        Vec3 base = at.subtract(axis.scale(length * 0.65));
        Vec3 ridge = at.add(eye.normalize().scale(width * 0.45));
        if (detail > 1) {
            wake(base, at, width * 2.8, light, fade * 0.48);
            wake(tip, at, width * 2.8, light, fade * 0.48);
        }
        quad(base, at.subtract(span), tip, ridge, dark, fade);
        quad(base, ridge, tip, at.add(span), light, fade);
        quad(
                base,
                ridge.subtract(span.scale(0.19)),
                tip,
                ridge.add(span.scale(0.19)),
                0xfff9ea,
                fade);
    }

    @Override
    public void close() {
        var mesh = out.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        RenderSystem.getModelViewStack().popMatrix();
        RenderSystem.applyModelViewMatrix();
    }
}
