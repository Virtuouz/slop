package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Random;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.FastColor;
import org.joml.Matrix4f;

/** A compass-fixed curtain of light. Its folds narrow as they approach the zenith. */
public final class SetSky {
    private SetSky() {}

    public static void draw(Matrix4f view, FilmSet set) {
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer =
                Tesselator.getInstance()
                        .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int sides = set == FilmSet.ARENA ? 240 : 24;
        for (int i = 0; i < sides; i++) {
            double a = i * 2 * Math.PI / sides;
            double b = (i + 1) * 2 * Math.PI / sides;
            for (int j = -1; j < 24; j++) {
                double low = j < 0 ? -Math.PI / 2 : j * Math.PI / 48;
                double high = (j + 1) * Math.PI / 48;
                int left = color(set, a, low);
                int right = color(set, b, low);
                vertex(buffer, view, a, low, left);
                vertex(buffer, view, b, low, right);
                vertex(buffer, view, b, high, color(set, b, high));
                vertex(buffer, view, a, high, color(set, a, high));
            }
        }
        if (set == FilmSet.ARENA) {
            Random stars = new Random(1001);
            for (int i = 0; i < 1100; i++) {
                double a = stars.nextDouble() * Math.PI * 2;
                double h = Math.asin(stars.nextDouble());
                double size = 0.001 + stars.nextDouble() * 0.002;
                vertex(buffer, view, a, h, 0xFFEFFF);
                vertex(buffer, view, a + size, h, 0xFFEFFF);
                vertex(buffer, view, a + size, h + size, 0xFFEFFF);
                vertex(buffer, view, a, h + size, 0xFFEFFF);
            }
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
    }

    private static void vertex(BufferBuilder buffer, Matrix4f view, double a, double h, int color) {
        double r = 30 * Math.cos(h);
        buffer.addVertex(
                        view,
                        (float) (r * Math.cos(a)),
                        (float) (30 * Math.sin(h)),
                        (float) (r * Math.sin(a)))
                .setColor(color | 0xFF000000);
    }

    private static int color(FilmSet set, double a, double h) {
        if (h <= 0 || set == FilmSet.CAVE) {
            return set.fog;
        }
        float rise = (float) Math.min(1, h * 3);
        if (set == FilmSet.PLAIN) {
            return FastColor.ARGB32.lerp(rise, set.fog, 0x526C9B);
        }
        double fold = 3 * Math.sin(6 * a + h) + 2 * Math.sin(12 * a - 3 * h);
        double band = Math.sin(16 * a + fold + 3 * h) + 0.5 * Math.cos(49 * a - fold);
        double veil = Math.sin(14 * h + 2 * Math.cos(5 * a) + Math.sin(9 * a));
        float brightness =
                (float) (0.5 + (0.15 * band + 0.17 * veil + 0.08 * Math.cos(4 * a)) * Math.cos(h));
        return FastColor.ARGB32.lerp(
                rise, set.fog, FastColor.ARGB32.lerp(brightness, 0x492463, 0xF8B3FF));
    }
}
