package io.github.virtuouz.slop.bosses.client.beam;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Textured quads in the world, given in world places. Drawn without the game's fog, so that a beam
 * stays visible far away.
 */
public final class Mesh {
    // What is farther than the game draws is drawn nearer, in the same place of the picture.
    private final double near;
    private final double far;
    private final Vec3 camera;
    private BufferBuilder buffer;

    /**
     * @param farthest how far away the game still draws
     */
    public Mesh(Vec3 camera, double farthest) {
        this.camera = camera;
        near = farthest * 0.6;
        far = farthest * 0.95;
    }

    Vec3 camera() {
        return camera;
    }

    /**
     * @param glowing adds its light to what is behind, rather than covering it
     */
    public void begin(ResourceLocation texture, boolean glowing) {
        RenderSystem.setShaderTexture(0, texture);
        if (glowing) {
            RenderSystem.blendFunc(770, 1);
        } else {
            RenderSystem.defaultBlendFunc();
        }
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        buffer =
                Tesselator.getInstance()
                        .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    public void vertex(double x, double y, double z, float u, float v, int color) {
        double dx = x - camera.x;
        double dy = y - camera.y;
        double dz = z - camera.z;
        double away = dx * dx + dy * dy + dz * dz;
        if (away > near * near) {
            away = Math.sqrt(away);
            double by = (far - (far - near) * near / away) / away;
            dx *= by;
            dy *= by;
            dz *= by;
        }
        buffer.addVertex((float) dx, (float) dy, (float) dz).setUv(u, v).setColor(color);
    }

    public void vertex(Vec3 at, float u, float v, int color) {
        vertex(at.x, at.y, at.z, u, v, color);
    }

    public void end() {
        MeshData data = buffer.build();
        if (data != null) {
            BufferUploader.drawWithShader(data);
        }
        buffer = null;
    }

    /** A color with its alpha, each from 0 to 1. */
    public static int color(float[] rgb, double alpha) {
        return (int) (Math.clamp(alpha, 0, 1) * 255) << 24
                | (int) (rgb[0] * 255) << 16
                | (int) (rgb[1] * 255) << 8
                | (int) (rgb[2] * 255);
    }

    public static float[] blend(float[] a, float[] b, double share) {
        float s = (float) Math.clamp(share, 0, 1);
        return new float[] {
            a[0] + (b[0] - a[0]) * s, a[1] + (b[1] - a[1]) * s, a[2] + (b[2] - a[2]) * s
        };
    }
}
