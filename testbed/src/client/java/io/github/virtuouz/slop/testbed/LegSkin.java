package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Continuous trouser strip with a four-pixel knee arc and independent boot yaw. */
final class LegSkin {
    private static final float[] DEPTH = {0, 4, 5, 6, 7, 8, 9, 10.3f, 12};
    private static final int[] U = {4, 8, 12, 0};

    private static Quaternionf down(Vec3 d) {
        return new Quaternionf().rotationTo(0, -1, 0, (float) d.x, (float) d.y, (float) d.z);
    }

    static void draw(
            PoseStack stack,
            VertexConsumer out,
            int light,
            int color,
            Vec3[] a,
            int i,
            Quaternionf boot,
            int u,
            int v,
            float pad,
            int height,
            boolean mirror) {
        var thigh = down(a[i + 1].subtract(a[i]));
        var shin = down(a[i + 2].subtract(a[i + 1]));
        float px = (float) Footwork.PIXEL;
        float width = (2 + pad) * px;
        var prev = new Vector3f[4];
        var ring = new Vector3f[4];
        for (int j = 0; j < 4; j++) {
            prev[j] = new Vector3f();
            ring[j] = new Vector3f();
        }
        var n = new Vector3f();
        for (int r = 0; r < DEPTH.length; r++) {
            var q =
                    r == 0
                            ? thigh
                            : r < 6
                                    ? new Quaternionf(thigh).slerp(shin, (r - 1) * .25f)
                                    : r == 6 ? shin : boot;
            var center = r == 0 ? a[i] : r <= 5 ? a[i + 1] : a[i + 2];
            float y =
                    r == 0
                            ? pad
                            : r <= 5 ? 6 - DEPTH[r] : r == 6 ? 1.75f : r == 7 ? .45f : -1.25f - pad;
            if (r == 5) {
                center = a[i + 2];
                y = 2.75f;
            }
            for (int j = 0; j < 4; j++)
                q.transform(
                                (j == 0 || j == 3) ? -width : width,
                                y * px,
                                j < 2 ? width : -width,
                                ring[j])
                        .add((float) center.x, (float) center.y, (float) center.z);
            if (r > 0)
                for (int j = 0; j < 4; j++) {
                    int k = (j + 1) % 4;
                    q.transform(j == 1 ? 1 : j == 3 ? -1 : 0, 0, j == 0 ? 1 : j == 2 ? -1 : 0, n);
                    for (int h = 0; h < 4; h++) {
                        boolean right = h == 1 || h == 2;
                        var point = (h < 2 ? ring : prev)[right ? k : j];
                        float x = u + U[j] + ((right ^ mirror) ? 4 : 0);
                        vertex(
                                stack,
                                out,
                                point,
                                color,
                                x / 64,
                                (v + 4 + DEPTH[h < 2 ? r : r - 1]) / height,
                                light,
                                n);
                    }
                }
            if (r == 0 || r == 8) {
                q.transform(0, r == 0 ? 1 : -1, 0, n);
                for (int j = 0; j < 4; j++)
                    vertex(
                            stack,
                            out,
                            ring[r == 0 ? j : 3 - j],
                            color,
                            (u + (r == 0 ? 4 : 8) + (j == 1 || j == 2 ? 4 : 0)) / 64f,
                            (v + (j < 2 ? 4 : 0)) / (float) height,
                            light,
                            n);
            }
            var tmp = prev;
            prev = ring;
            ring = tmp;
        }
    }

    private static void vertex(
            PoseStack s,
            VertexConsumer out,
            Vector3f p,
            int color,
            float u,
            float v,
            int light,
            Vector3f n) {
        out.addVertex(s.last(), p)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(s.last(), n.x, n.y, n.z);
    }
}
