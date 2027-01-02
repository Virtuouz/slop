package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Vector3f;

/** Finish the first-person shaft inside the rear glove. The world model stays full length. */
record GloveEnd(VertexConsumer out, Vector3f end, Vector3f axis) implements VertexConsumer {
    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        float behind = (x - end.x) * axis.x + (y - end.y) * axis.y + (z - end.z) * axis.z;
        float d = Math.max(0, -behind);
        out.addVertex(x + d * axis.x, y + d * axis.y, z + d * axis.z);
        return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        out.setColor(r, g, b, a);
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        out.setUv(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        out.setUv1(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        out.setUv2(u, v);
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        out.setNormal(x, y, z);
        return this;
    }
}
