package io.github.virtuouz.slop.bosses.client.celophane;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.client.sky.SkyLayers;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/**
 * Her eye behind the hole in the sky, in the pixels of the game: it opens, searches, finds who
 * looks at it, and closes as she comes out. All of it follows from how long the sky has been
 * broken.
 */
public final class CelophaneEye {
    // In seconds since the sky broke. The pieces are still falling when it opens.
    private static final float OPENS = 1.5F;
    private static final float OPEN = 3.5F;
    private static final float FOUND = 8;
    private static final float CLOSES = 10.4F;
    private static final float CLOSED = 11.6F;

    // Half its width and height, where 1 is from the middle of the break to the end of its cracks.
    private static final float WIDE = 0.34F;
    private static final float HIGH = 0.19F;
    private static final float PIXEL = 0.01F;
    private static final float IRIS = 0.15F;

    // Where it looks while it searches, a moment each, as shares of its white.
    private static final float[][] LOOKS = {
        {-0.8F, 0.1F}, {0.7F, -0.4F}, {0.2F, 0.6F}, {-0.4F, -0.6F}, {0.9F, 0.2F}
    };

    private CelophaneEye() {}

    public static void register() {
        SkyLayers.register(SlopBosses.id("celophane_eye"), CelophaneEye::render);
    }

    private static void render(SkyLayers.Frame frame) {
        float t = frame.seconds();
        float open =
                Math.min(
                        smooth((t - OPENS) / (OPEN - OPENS)),
                        1 - smooth((t - CLOSES) / (CLOSED - CLOSES)));
        if (open <= 0) {
            return;
        }
        float lookX = 0;
        float lookY = 0;
        if (t < FOUND) {
            float each = (FOUND - OPEN) / LOOKS.length;
            float at = Math.max(0, t - OPEN) / each;
            int i = Math.min((int) at, LOOKS.length - 1);
            float[] from = i == 0 ? new float[] {0, 0} : LOOKS[i - 1];
            // It darts, then holds.
            float share = smooth((at - i) * 4);
            float[] to = LOOKS[i];
            lookX = Mth.lerp(share, from[0], to[0]);
            lookY = Mth.lerp(share, from[1], to[1]);
        } else {
            float share = 1 - smooth((t - FOUND) * 5);
            lookX = LOOKS[LOOKS.length - 1][0] * share;
            lookY = LOOKS[LOOKS.length - 1][1] * share;
        }
        // Having found them, the slit narrows.
        float slit = Mth.lerp(smooth((t - FOUND) * 2), 0.055F, 0.022F);
        draw(frame, open, lookX * (WIDE - IRIS), lookY * (HIGH - IRIS * 0.5F), slit);
    }

    private static void draw(
            SkyLayers.Frame frame, float open, float irisX, float irisY, float slit) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        BufferBuilder buffer =
                Tesselator.getInstance()
                        .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int across = Mth.ceil(WIDE / PIXEL) + 3;
        int up = Mth.ceil(HIGH / PIXEL) + 3;
        for (int column = -across; column < across; column++) {
            for (int row = -up; row < up; row++) {
                float x = (column + 0.5F) * PIXEL;
                float y = (row + 0.5F) * PIXEL;
                int color = color(x, y, open, irisX, irisY, slit);
                if (color == 0) {
                    continue;
                }
                float left = column * PIXEL;
                float bottom = row * PIXEL;
                // A little behind the sky, so the edge of the hole lies over it.
                float z = -0.06F;
                buffer.addVertex(frame.matrix(), left, bottom, z).setColor(color);
                buffer.addVertex(frame.matrix(), left + PIXEL, bottom, z).setColor(color);
                buffer.addVertex(frame.matrix(), left + PIXEL, bottom + PIXEL, z).setColor(color);
                buffer.addVertex(frame.matrix(), left, bottom + PIXEL, z).setColor(color);
            }
        }
        MeshData mesh = buffer.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }
        RenderSystem.enableCull();
    }

    /** One pixel of it, or 0 for none. Colors of a sun behind the moon: black, gold and white. */
    private static int color(float x, float y, float open, float irisX, float irisY, float slit) {
        float side = x / WIDE;
        if (Math.abs(side) >= 1) {
            return 0;
        }
        float lid = HIGH * (1 - side * side) * open;
        float outside = Math.abs(y) - lid;
        if (outside > 3 * PIXEL) {
            return 0;
        }
        if (outside > 0) {
            // The rim of its lids, glowing like the edge of an eclipse.
            return outside < PIXEL
                    ? FastColor.ARGB32.color(255, 255, 244, 214)
                    : FastColor.ARGB32.color(outside < 2 * PIXEL ? 150 : 60, 255, 190, 92);
        }
        float fromIris = (float) Math.hypot(x - irisX, y - irisY);
        // A shadow under each lid.
        float shade = Mth.clamp(-outside / (4 * PIXEL), 0.35F, 1);
        if (fromIris < IRIS) {
            float pupil = (float) Math.hypot((x - irisX) * IRIS / slit, y - irisY) / IRIS;
            if (pupil < 0.85F) {
                return FastColor.ARGB32.color(255, 6, 2, 4);
            }
            if (pupil < 1.1F) {
                return shaded(255, 252, 232, shade);
            }
            float out = fromIris / IRIS;
            double angle = Math.atan2(y - irisY, x - irisX);
            float ray = 0.82F + 0.18F * (float) Math.sin(angle * 17 + Math.sin(angle * 5) * 3);
            if (out > 0.86F) {
                return shaded(104, 38, 14, shade);
            }
            return shaded(
                    (int) (255 * ray),
                    (int) (Mth.lerp(out, 214, 108) * ray),
                    (int) (Mth.lerp(out, 120, 24) * ray),
                    shade);
        }
        if (fromIris < IRIS + 1.5F * PIXEL) {
            return shaded(40, 14, 10, shade);
        }
        float far = Math.abs(side);
        return shaded(
                (int) Mth.lerp(far, 226, 92),
                (int) Mth.lerp(far, 214, 66),
                (int) Mth.lerp(far, 196, 58),
                shade);
    }

    private static int shaded(int red, int green, int blue, float shade) {
        return FastColor.ARGB32.color(
                255, (int) (red * shade), (int) (green * shade), (int) (blue * shade));
    }

    private static float smooth(float value) {
        return (float) Mth.smoothstep(Mth.clamp(value, 0, 1));
    }
}
