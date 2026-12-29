package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.api.fx.Inputs;
import java.util.Arrays;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Add heat before choosing a color. Adjacent clusters share both pixels and depth at the seam. */
public final class HeatPicture {
    public static final int TILE = 12;
    public final int size;
    public final int stride;
    public final int[] cover, light;
    public final float[] depth;
    public final boolean[] occupied;
    public float left, bottom, dx, dy;
    private final float[] heat, haze, embers, weight, flowX, flowY;
    private final float[] px = new float[FireField.LIMIT],
            py = new float[FireField.LIMIT],
            distance = new float[FireField.LIMIT];

    public HeatPicture(int level) {
        size = 96 >> level;
        stride = size / TILE + 1;
        depth = new float[stride * stride];
        weight = new float[depth.length];
        occupied = new boolean[depth.length];
        cover = new int[size * size];
        light = new int[cover.length];
        heat = new float[cover.length];
        flowX = new float[cover.length];
        flowY = new float[cover.length];
        haze = new float[cover.length];
        embers = new float[cover.length];
    }

    public boolean paint(
            FireField field,
            float partial,
            Inputs in,
            Vec3 eye,
            Vector3f side,
            Vector3f up,
            Vector3f look,
            float width,
            float height) {
        if (!project(field, partial, eye, side, up, look, width, height)) return false;
        paintVisible(field, partial, in, side, up);
        return true;
    }

    /** Cull before competing for one of this frame's texture uploads. */
    public boolean project(
            FireField field,
            float partial,
            Vec3 eye,
            Vector3f side,
            Vector3f up,
            Vector3f look,
            float width,
            float height) {
        FirePlan plan = field.plan;
        float right = -Float.MAX_VALUE, top = right;
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE;
        float nearest = Float.MAX_VALUE;
        for (int i = 0; i < field.count; i++) {
            FireField.Parcel p = field.parcels[i];
            distance[i] = 0;
            float age = p.age + partial;
            if (age < 0 || age >= p.life) continue;
            float dt = Math.min(partial, age);
            float x = (float) (p.x - eye.x) + dt * p.vx,
                    y = (float) (p.y - eye.y) + dt * p.vy,
                    z = (float) (p.z - eye.z) + dt * p.vz;
            float d = look.dot(x, y, z);
            if (d < .1F) continue;
            float u = side.dot(x, y, z) / d, v = up.dot(x, y, z) / d;
            float r = plan.radius() * 2 / d;
            if (Math.abs(u) > width + r || Math.abs(v) > height + r) continue;
            px[i] = u;
            py[i] = v;
            distance[i] = d;
            nearest = Math.min(nearest, d);
            minX = Math.min(minX, u - r);
            right = Math.max(right, u + r);
            minY = Math.min(minY, v - r);
            top = Math.max(top, v + r);
        }
        if (right < minX) return false;
        boundsX = minX;
        boundsY = minY;
        boundsRight = right;
        boundsTop = top;
        closest = nearest;
        return true;
    }

    private float boundsX, boundsY, boundsRight, boundsTop, closest;

    public void paintVisible(
            FireField field, float partial, Inputs in, Vector3f side, Vector3f up) {
        FirePlan plan = field.plan;
        left = boundsX;
        bottom = boundsY;
        float nearest = closest, right = boundsRight, top = boundsTop;
        // Keep nearly stationary flames on a steady pixel grid.
        float grain = plan.radius() * 9 / (nearest * size);
        dx = Math.max(grain, (right - left) / (size - 2));
        dy = Math.max(grain, (top - bottom) / (size - 2));
        left = (float) Math.floor(left / dx) * dx;
        bottom = (float) Math.floor(bottom / dy) * dy;
        Arrays.fill(depth, 0);
        Arrays.fill(weight, 0);
        Arrays.fill(occupied, false);
        Arrays.fill(heat, 0);
        Arrays.fill(flowX, 0);
        Arrays.fill(flowY, 0);
        Arrays.fill(haze, 0);
        Arrays.fill(embers, 0);
        for (int i = 0; i < field.count; i++) {
            if (distance[i] > 0)
                add(
                        field.parcels[i],
                        partial,
                        (px[i] - left) / dx,
                        (py[i] - bottom) / dy,
                        distance[i],
                        plan,
                        side,
                        up);
        }
        for (int k = 0; k < depth.length; k++)
            depth[k] = weight[k] > 0 ? depth[k] / weight[k] : nearest;
        shade(plan, in, field.tick + partial);
    }

    private void add(
            FireField.Parcel p,
            float partial,
            float x,
            float y,
            float d,
            FirePlan plan,
            Vector3f side,
            Vector3f up) {
        float age = p.age + partial, t = age / p.life;
        float r = plan.radius() / d;
        float radius =
                r
                        * (p.spark
                                ? .1F * (1 - t)
                                : p.smoke ? 1.35F + t * .6F : .64F + Math.min(1, t * 4) * .66F);
        float rx = Math.max(p.spark ? 1.05F : 1.6F, radius / dx),
                ry = Math.max(p.spark ? 1.05F : 1.6F, radius / dy);
        float strength =
                p.spark
                        ? 1.6F * (1 - t)
                        : p.smoke
                                ? plan.smoke() * t * (1 - t) * 2
                                : p.power * (1 - t) * (1 - t) * Math.min(1, age * 10);
        float[] target = p.spark ? embers : p.smoke ? haze : heat;
        int x0 = Math.max(0, (int) (x - rx)), x1 = Math.min(size - 1, (int) (x + rx));
        int y0 = Math.max(0, (int) (y - ry)), y1 = Math.min(size - 1, (int) (y + ry));
        // Carry the noise with the parcel. Blend its coordinates wherever hot parcels overlap.
        float sx = (float) (p.startX % 4096),
                sy = (float) (p.startY % 4096),
                sz = (float) (p.startZ % 4096);
        float originX = side.dot(sx, sy, sz) / plan.radius();
        float originY = up.dot(sx, sy, sz) / plan.radius() - age * .08F;
        for (int j = y0; j <= y1; j++) {
            float v = (j + .5F - y) / ry;
            for (int i = x0; i <= x1; i++) {
                float u = (i + .5F - x) / rx;
                float a = 1 - u * u - v * v;
                if (a <= 0) continue;
                int k = j * size + i;
                float amount = strength * a * a;
                target[k] += amount;
                if (target == heat) {
                    flowX[k] += amount * (originX + (i + .5F - x) * dx / r);
                    flowY[k] += amount * (originY + (j + .5F - y) * dy / r);
                }
            }
        }
        // Each corner follows nearby heat on both sides of the tile boundary.
        for (int j = y0 / TILE; j <= y1 / TILE + 1; j++) {
            for (int i = x0 / TILE; i <= x1 / TILE + 1; i++) {
                float u = (i * TILE - x) / (rx + TILE), v = (j * TILE - y) / (ry + TILE);
                float w = strength * Math.max(0, 1 - u * u) * Math.max(0, 1 - v * v);
                int k = j * stride + i;
                weight[k] += w;
                depth[k] += w * d;
            }
        }
    }

    private void shade(FirePlan plan, Inputs in, float time) {
        int hot = plan.hot().colorAt(in),
                gold = plan.gold().colorAt(in),
                flame = plan.flame().colorAt(in),
                coal = plan.coal().colorAt(in);
        float opacity = plan.cover().at(in), glow = plan.glow().at(in);

        for (int i = 0; i < heat.length; i++) {
            cover[i] = light[i] = 0;
            if (heat[i] + haze[i] + embers[i] < .005F) continue;
            int x = i % size, y = i / size;
            float fire = heat[i];
            if (fire > .01F) {
                float u = flowX[i] / fire, v = flowY[i] / fire;
                float tear =
                        Noise.at(u * 2.6F, v * 1.8F, time * .13F)
                                + .58F * Noise.at(u * 6.8F, v * 4.9F, time * .18F)
                                - .79F;
                fire = Math.max(0, fire + tear * Math.min(1.35F, fire * 2.35F));
            }
            float spark = Math.min(1, embers[i] * 2);
            float f = Math.max(fire, spark * .65F);
            int color =
                    f > .62F
                            ? mix(gold, hot, (f - .62F) * 3)
                            : f > .3F
                                    ? mix(flame, gold, (f - .3F) * 3.125F)
                                    : mix(coal, flame, f / .3F);
            float smoke = Math.min(plan.smoke(), haze[i]);
            float a = Math.clamp((fire - .085F) * 6, 0, 1);
            float alpha = Math.max(smoke, Math.max(a, spark));
            cover[i] = channel(alpha * opacity) << 24 | color;
            float shine = Math.min(.65F, heat[i] * .49F) + spark + smoke * 1.7F;
            light[i] = 0xff000000 | mix(0, color, glow * shine);
            occupied[y / TILE * stride + x / TILE] = true;
        }
    }

    private static int channel(float v) {
        return Math.clamp((int) (255 * v), 0, 255);
    }

    private static int mix(int a, int b, float f) {
        int t = Math.clamp((int) (f * 256), 0, 256);
        return (((a & 0xff00ff) * (256 - t) + (b & 0xff00ff) * t) >>> 8 & 0xff00ff)
                | (((a & 0xff00) * (256 - t) + (b & 0xff00) * t) >>> 8 & 0xff00);
    }
}
