package io.github.virtuouz.slop.occupations.client.body;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;

/** Takes faces instead of drawing them, and tells how far a ray along z gets. */
final class Rays implements VertexConsumer {
    private static final float EDGE_ON = 0.05F;

    // Four corners each, in blocks.
    private final List<float[]> faces = new ArrayList<>();
    private float[] face = new float[12];
    private int corner;

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        face[corner * 3] = x;
        face[corner * 3 + 1] = y;
        face[corner * 3 + 2] = z;
        if (++corner == 4) {
            faces.add(face);
            face = new float[12];
            corner = 0;
        }
        return this;
    }

    boolean isEmpty() {
        return faces.isEmpty();
    }

    /**
     * The z of the first face that a ray at x, y meets, or NaN.
     *
     * @param back whether the ray comes from behind, where z is large
     */
    float meet(float x, float y, boolean back) {
        float best = Float.NaN;
        for (float[] f : faces) {
            float ax = f[3] - f[0];
            float ay = f[4] - f[1];
            float bx = f[9] - f[0];
            float by = f[10] - f[1];
            float area = ax * by - ay * bx;
            float size = (float) (Math.hypot(ax, ay) * Math.hypot(bx, by));
            if (size == 0 || Math.abs(area) < EDGE_ON * size) {
                continue;
            }
            // All faces are parallelograms, so two shares say where a point is on one.
            float dx = x - f[0];
            float dy = y - f[1];
            float a = (dx * by - dy * bx) / area;
            float b = (ax * dy - ay * dx) / area;
            if (a < 0 || a > 1 || b < 0 || b > 1) {
                continue;
            }
            float z = f[2] + a * (f[5] - f[2]) + b * (f[11] - f[2]);
            if (Float.isNaN(best) || (back ? z > best : z < best)) {
                best = z;
            }
        }
        return best;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        return this;
    }
}
