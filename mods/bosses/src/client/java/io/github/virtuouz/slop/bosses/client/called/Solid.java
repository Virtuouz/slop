package io.github.virtuouz.slop.bosses.client.called;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.bosses.SlopBosses;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;

/**
 * Faces of one color that give their own light. All that is called is drawn with this one brush, so
 * that a whole crowd is a single draw.
 */
final class Solid {
    private static final RenderType TYPE =
            RenderType.entitySolid(SlopBosses.id("textures/effect/bula_plain.png"));

    private final VertexConsumer buffer;
    private final PoseStack.Pose pose;

    Solid(MultiBufferSource buffers, PoseStack.Pose pose) {
        buffer = buffers.getBuffer(TYPE);
        this.pose = pose;
    }

    static int color(int rgb) {
        return FastColor.ARGB32.opaque(rgb);
    }

    static int blend(int from, int to, float share) {
        return FastColor.ARGB32.lerp(share, color(from), color(to));
    }

    /** Seen only from where its corners run counterclockwise. */
    void face(float[] a, float[] b, float[] c, float[] d, int color) {
        corner(a, color);
        corner(b, color);
        corner(c, color);
        corner(d, color);
    }

    private void corner(float[] at, int color) {
        // Straight up whatever the pose, so that the game shades all of it alike.
        buffer.addVertex(pose, at[0], at[1], at[2])
                .setColor(color)
                .setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0, 1, 0);
    }

    /**
     * @param inward only the far sides are seen, from inside: around a smaller box that is its
     *     outline
     */
    void box(
            float x0, float y0, float z0, float x1, float y1, float z1, boolean inward, int color) {
        float[][] p = new float[8][];
        for (int i = 0; i < 8; i++) {
            p[i] =
                    new float[] {
                        (i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1
                    };
        }
        int[][] faces = {
            {0, 2, 3, 1}, {4, 5, 7, 6}, {0, 4, 6, 2}, {1, 3, 7, 5}, {2, 6, 7, 3}, {0, 1, 5, 4}
        };
        for (int[] f : faces) {
            if (inward) {
                face(p[f[3]], p[f[2]], p[f[1]], p[f[0]], color);
            } else {
                face(p[f[0]], p[f[1]], p[f[2]], p[f[3]], color);
            }
        }
    }

    /** A box and its outline, this much wider. */
    void outlined(
            float x0,
            float y0,
            float z0,
            float x1,
            float y1,
            float z1,
            float rim,
            int in,
            int out) {
        box(x0, y0, z0, x1, y1, z1, false, in);
        box(x0 - rim, y0 - rim, z0 - rim, x1 + rim, y1 + rim, z1 + rim, true, out);
    }
}
