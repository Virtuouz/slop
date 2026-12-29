package io.github.virtuouz.slop.core.impl.fx;

import org.joml.Vector3f;

/** Visible cap of an ellipsoid, in the attachment's axes. */
public final class Lens {
    private final Vector3f pole, left, up;
    private final float depth, horizon;

    public Lens(Vector3f eye, float depth, float radius) {
        // Undo the flattening. On a sphere the tangent points lie on a circle
        // in the plane eye dot point = radius squared.
        this.depth = depth;
        pole = new Vector3f(eye.x, eye.y, eye.z / depth);
        float distance = pole.length();
        if (distance < 1e-6F) pole.set(0, 0, 1);
        else pole.div(distance);
        horizon = distance > radius ? Math.max(0, radius) / distance : 0;
        left = new Vector3f(pole.z, 0, -pole.x);
        if (left.lengthSquared() < 1e-12F) left.set(1, 0, 0);
        else left.normalize();
        up = pole.cross(left, new Vector3f());
    }

    /** Radial texture coordinate 0 at the near pole, 1 on the outline. */
    public Vector3f surface(float x, float y, float radius, float v) {
        float r = v * (float) Math.sqrt(1 - horizon * horizon);
        float z = (float) Math.sqrt(Math.max(0, 1 - r * r));
        return map(x * r, y * r, z * radius);
    }

    /** Extend the tangent circle outwards for a rim or fan. */
    public Vector3f rim(float x, float y, float radius, float back) {
        float r = (float) Math.sqrt(1 - horizon * horizon);
        return map(x * r, y * r, horizon * radius + back);
    }

    private Vector3f map(float x, float y, float z) {
        Vector3f point = new Vector3f(left).mul(x).fma(y, up).fma(z, pole);
        point.z *= depth;
        return point;
    }
}
