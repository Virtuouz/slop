package io.github.virtuouz.slop.vigils.client.journey;

import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import io.github.virtuouz.slop.vigils.client.Noise;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

/** What the traveler sees below the water: the ferryman comes for his fare. */
final class Depths {
    private static final int WATER = 0xFF070A13;
    private static final int BUBBLES = 34;

    private Depths() {}

    /**
     * Fills the view.
     *
     * @param near how close he has come, from 0 to 1
     */
    static void draw(GuiGraphics graphics, float near) {
        double time = ClientJourneys.now() / 20;
        int wide = graphics.guiWidth();
        int high = graphics.guiHeight();
        graphics.fill(0, 0, wide, high, WATER);
        graphics.flush();
        float far = Noise.mix(80, 27, near * near * (3 - 2 * near));
        float upright = (float) Math.toRadians(Noise.mix(66, 50, near));
        ferryman(near, far, upright, (float) wide / high, time);
        bubbles(graphics, wide, high, upright, time);
    }

    private static void ferryman(float near, float far, float upright, float shape, double time) {
        RenderSystem.clear(GlConst.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(
                new Matrix4f().setPerspective(upright, shape, 1, 400),
                VertexSorting.DISTANCE_TO_ORIGIN);
        Matrix4fStack view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.identity();
        view.translate(
                (float) Math.sin(time * 0.7) * 1.5F,
                -34 + (float) Math.sin(time * 1.3) * 0.8F,
                -far);
        // He looks at whoever sinks.
        view.rotateY((float) Math.PI);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, Ferryman.TEXTURE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        BufferBuilder out =
                Tesselator.getInstance()
                        .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float flickers = 0.8F + 0.3F * Noise.smooth(time * 7, 1);
        Ferryman.get().draw(out, (at, way, glows) -> light(at, way, glows, near, flickers));
        BufferUploader.drawWithShader(out.buildOrThrow());
        RenderSystem.enableCull();
        view.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.restoreProjectionMatrix();
        // What comes after lies over it, as all of the screen does.
        RenderSystem.clear(GlConst.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    /** Cold light from before him, and a warm one that rises from below as he comes near. */
    private static int light(Vector3f at, Vector3f way, boolean glows, float near, float flickers) {
        if (glows) {
            return -1;
        }
        float cold = shine(at, way, 0, 40, -22, 60);
        float warm = shine(at, way, 0, -6, -10, 42) * near * flickers;
        // Whoever is far away is lost in the water.
        float clear = 0.45F + 0.55F * near;
        float red = (0.3F + cold * 0.9F) * clear + warm * 1.4F;
        float green = (0.36F + cold * 1.05F) * clear + warm * 0.7F;
        float blue = (0.5F + cold * 1.45F) * clear + warm * 0.25F;
        return 0xFF000000 | part(red) << 16 | part(green) << 8 | part(blue);
    }

    private static float shine(Vector3f at, Vector3f way, float x, float y, float z, float range) {
        Vector3f to = new Vector3f(x, y, z).sub(at);
        float far = to.length();
        return Math.max(0, to.dot(way) / far * 0.8F + 0.2F) * Math.max(0, 1 - far / range);
    }

    private static int part(float bright) {
        return Math.clamp(Math.round(bright * 255), 0, 255);
    }

    private static void bubbles(
            GuiGraphics graphics, int wide, int high, float upright, double time) {
        double scale = high / 2.0 / Math.tan(upright / 2);
        for (int i = 0; i < BUBBLES; i++) {
            double life = time * 0.35 + Noise.at(i, 3, 1);
            double rises = life - Math.floor(life);
            double far = 10 + Noise.at(i, 3, 2) * 50;
            double x = (Noise.at(i, 3, 3) - 0.5) * 46 + Math.sin(time * 2 + i) * 1.2;
            int size = Math.max(1, (int) ((0.3 + Noise.at(i, 3, 4) * 0.6) * scale / far));
            int left = (int) (wide / 2.0 + x * scale / far);
            int top = (int) (high / 2.0 + (24 - rises * 52) * scale / far);
            graphics.fill(
                    left,
                    top,
                    left + size,
                    top + size,
                    0xFF000000 | (i % 3 == 0 ? 0x50689C : 0x32426A));
        }
    }
}
