package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.api.fx.Inputs;
import java.util.Arrays;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Add heat before choosing a color. Adjacent clusters share both pixels and depth at the seam. */
public final class HeatPicture {
    public static final int TILE = 8;
    public final int size;
    public final int stride;
    public final int[] cover, light;
    public final float[] depth;
    public final boolean[] occupied;
    public final int[] tileX, tileY;
    public float pixel;
    public int tiles;
    private final int[] order = new int[FireField.LIMIT];
    private final int[] slots;
    private final float[] priority = new float[FireField.LIMIT];
    private int visible;
    private float smokeX, smokeY;
    private final float[] heat, haze, embers, flowX, flowY;
    private final float[] px = new float[FireField.LIMIT],
            py = new float[FireField.LIMIT],
            distance = new float[FireField.LIMIT];

    public HeatPicture(int level) {
        size = 96 >> level;
        stride = size / TILE;
        tileX = new int[stride * stride];
        tileY = new int[tileX.length];
        slots = new int[Integer.highestOneBit(tileX.length) * 4];
        depth = new float[tileX.length * 4];

        occupied = new boolean[tileX.length];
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
        visible = 0;
        // Anchor the wisps to the world while the eye moves.
        smokeX = (float) ((eye.x * side.x + eye.y * side.y + eye.z * side.z) % 4096);
        smokeY = (float) ((eye.x * up.x + eye.y * up.y + eye.z * up.z) % 4096);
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
            float u = side.dot(x, y, z), v = up.dot(x, y, z);
            float r = plan.radius() * 2 + (p.smoke ? 3 : 0);
            if (Math.abs(u) > width * d + r || Math.abs(v) > height * d + r) continue;
            px[i] = u / plan.pixel();
            py[i] = v / plan.pixel();
            distance[i] = d;
            // Spend space on fresh fire first, then sparks and finally mist.
            priority[i] = (p.smoke ? 2 : p.spark ? 1 : 0) + age / p.life;
            int j = visible++;
            while (j > 0 && priority[order[j - 1]] > priority[i]) {
                order[j] = order[j - 1];
                j--;
            }
            order[j] = i;
        }
        return visible > 0;
    }

    /** Pack only occupied world tiles into a fixed atlas. A full atlas never changes the scale. */
    private int tile(int x, int y, boolean create) {
        int mask = slots.length - 1;
        int slot = (x * 73 + y * 151) & mask;
        while (slots[slot] != 0) {
            int k = slots[slot] - 1;
            if (tileX[k] == x && tileY[k] == y) return k;
            slot = (slot + 1) & mask;
        }
        if (!create || tiles == tileX.length) return -1;
        tileX[tiles] = x;
        tileY[tiles] = y;
        slots[slot] = tiles + 1;
        return tiles++;
    }

    public void paintVisible(
            FireField field, float partial, Inputs in, Vector3f side, Vector3f up) {
        FirePlan plan = field.plan;
        pixel = plan.pixel();
        tiles = 0;
        Arrays.fill(slots, 0);
        Arrays.fill(depth, 0);

        Arrays.fill(occupied, false);
        Arrays.fill(heat, 0);
        Arrays.fill(flowX, 0);
        Arrays.fill(flowY, 0);
        Arrays.fill(haze, 0);
        Arrays.fill(embers, 0);
        for (int j = 0; j < visible; j++) {
            int i = order[j];
            FireField.Parcel p = field.parcels[i];
            float age = p.age + partial, t = age / p.life;
            float r = plan.radius() / pixel;
            float radius =
                    Math.max(
                            p.spark ? 1.05F : 1.6F,
                            r
                                    * (p.spark
                                            ? .1F * (1 - t)
                                            : p.smoke
                                                    ? 1.4F + t * .72F
                                                    : .64F + Math.min(1, t * 4) * .66F));
            float strength =
                    p.spark
                            ? 1.6F * (1 - t)
                            : p.smoke
                                    ? plan.smoke() * t * (1 - t) * 3.8F
                                    : p.power * (1 - t) * (1 - t) * Math.min(1, age * 10);
            float sx = (float) (p.startX % 4096),
                    sy = (float) (p.startY % 4096),
                    sz = (float) (p.startZ % 4096);
            float originX = side.dot(sx, sy, sz) / plan.radius(),
                    originY = up.dot(sx, sy, sz) / plan.radius() - age * .08F;
            float spanX = p.smoke ? side.dot(p.sweepX, p.sweepY, p.sweepZ) / pixel : 0;
            float spanY = p.smoke ? up.dot(p.sweepX, p.sweepY, p.sweepZ) / pixel : 0;
            int samples = Math.clamp((int) Math.ceil(Math.hypot(spanX, spanY) / radius * 2), 1, 32);
            for (int n = 0; n < samples; n++) {
                float along = (n + .5F) / samples - .5F;
                add(
                        p,
                        px[i] + along * spanX,
                        py[i] + along * spanY,
                        radius,
                        strength / samples,
                        r,
                        originX,
                        originY);
            }
        }
        // The same world corner gets the same depth regardless of its atlas address.
        for (int k = 0; k < tiles; k++) {
            for (int corner = 0; corner < 4; corner++) {
                int left = tile(tileX[k] + ((corner & 1) == 0 ? -1 : 1), tileY[k], false);
                int below = tile(tileX[k], tileY[k] + (corner < 2 ? -1 : 1), false);
                if (left >= 0 && left < k) {
                    depth[4 * k + corner] = depth[4 * left + (corner ^ 1)];
                    continue;
                }
                if (below >= 0 && below < k) {
                    depth[4 * k + corner] = depth[4 * below + (corner ^ 2)];
                    continue;
                }
                float x = (tileX[k] + (corner & 1)) * TILE, y = (tileY[k] + (corner >> 1)) * TILE;
                float total = 0, sum = 0;
                for (int j = 0; j < visible; j++) {
                    int i = order[j];
                    float u = x - px[i], v = y - py[i];
                    float w = 1 / (TILE * TILE + u * u + v * v);
                    w *= w;
                    sum += w * distance[i];
                    total += w;
                }
                depth[4 * k + corner] = sum / total;
            }
        }
        shade(plan, in, field.tick + partial);
    }

    private void add(
            FireField.Parcel p,
            float x,
            float y,
            float radius,
            float strength,
            float r,
            float originX,
            float originY) {
        int cx = (int) Math.floor(x / TILE), cy = (int) Math.floor(y / TILE);
        int reach = Math.min(stride, (int) Math.ceil(radius / TILE));
        float[] target = p.spark ? embers : p.smoke ? haze : heat;
        // Visit the center first even when one large parcel exhausts the budget.
        for (int ring = 0; ring <= reach; ring++) {
            for (int ty = cy - ring; ty <= cy + ring; ty++) {
                for (int tx = cx - ring; tx <= cx + ring; tx++) {
                    if (Math.max(Math.abs(tx - cx), Math.abs(ty - cy)) != ring) continue;
                    float ox = tx * TILE + .5F - x, oy = ty * TILE + .5F - y;
                    if (ox >= radius
                            || oy >= radius
                            || ox + TILE <= -radius
                            || oy + TILE <= -radius) continue;
                    int tile = tile(tx, ty, true);
                    if (tile < 0) continue;
                    int start = tile / stride * TILE * size + tile % stride * TILE;
                    for (int j = 0; j < TILE; j++) {
                        float v = (oy + j) / radius;
                        for (int i = 0; i < TILE; i++) {
                            float u = (ox + i) / radius;
                            float a = 1 - u * u - v * v;
                            if (a <= 0) continue;
                            int k = start + j * size + i;
                            float amount = strength * a * (p.smoke ? 1 : a);
                            target[k] += amount;
                            if (target == heat) {
                                flowX[k] += amount * (originX + (ox + i) / r);
                                flowY[k] += amount * (originY + (oy + j) / r);
                            }
                        }
                    }
                }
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
            int tile = y / TILE * stride + x / TILE;
            float smoke = 0;
            if (haze[i] > 0) {
                float u = (smokeX + (tileX[tile] * TILE + x % TILE) * pixel) / plan.radius();
                float v =
                        (smokeY + (tileY[tile] * TILE + y % TILE) * pixel) / plan.radius()
                                - time * .035F;
                float wisps =
                        Noise.at(u * 1.6F, v * 2.1F, time * .04F)
                                + .5F * Noise.at(u * 4, v * 5, time * .07F);
                smoke = Math.min(plan.smoke(), haze[i]) * Math.clamp((wisps - .32F) * 2, 0, 1);
            }
            float a = Math.clamp((fire - .085F) * 6, 0, 1);
            float alpha = Math.max(smoke, Math.max(a, spark));
            cover[i] = channel(alpha * opacity) << 24 | color;
            float shine = Math.min(.65F, heat[i] * .49F) + spark + smoke * 1.7F;
            light[i] = 0xff000000 | mix(0, color, glow * shine);
            occupied[tile] = true;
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
