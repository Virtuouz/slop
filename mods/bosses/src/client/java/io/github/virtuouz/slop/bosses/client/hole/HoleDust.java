package io.github.virtuouz.slop.bosses.client.hole;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.bosses.hole.HoleLook;
import io.github.virtuouz.slop.bosses.hole.HolePhase;
import net.minecraft.world.phys.Vec3;

/**
 * Streaks of dust and light that spiral into a hole, ever faster. They come from all round and
 * flatten into the disk, and turn the way it does. Each is only a function of the time, so there is
 * nothing to keep.
 */
final class HoleDust {
    // Squares along each streak.
    private static final int PIECES = 7;

    private HoleDust() {}

    /**
     * @param eye from the hole's middle
     * @param right the way to the right on the screen, a unit long
     * @param up the way up on it
     * @param cell how wide one of the picture's coarse pixels is, a block away
     */
    static void draw(
            VertexConsumer out,
            HoleLook look,
            HolePhase phase,
            double seconds,
            Vec3 eye,
            Vec3 right,
            Vec3 up,
            double cell) {
        if (phase.dust() <= 0.01F || look.reach() <= 0) {
            return;
        }
        Vec3 axis = look.axis();
        Vec3 one =
                axis.cross(Math.abs(axis.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0))
                        .normalize();
        Vec3 two = axis.cross(one);
        double sphere = look.radius() * phase.sphere();
        double reach = Math.max(look.reach(), look.radius() * 2);
        double turning = Math.signum(look.speed() == 0 ? 1 : look.speed());
        // Where it ends: in the sphere, or in the point it opens in.
        double end = sphere * 1.05;
        for (int i = 0; i < look.dust(); i++) {
            double life = 2.8 + 2.6 * random(i, 1);
            double run = seconds / life + random(i, 2);
            int round = (int) Math.floor(run);
            double p = run - round;
            int seed = i + round * 8191;
            double angle = random(seed, 3) * Math.PI * 2;
            double lift = random(seed, 4) * 2 - 1;
            double far = reach * (0.45 + 0.55 * random(seed, 5));
            boolean spark = random(seed, 6) < 0.16 * look.colors().accentAmount();
            float show = (float) (Math.min(1, p * 4) * Math.min(1, (1 - p) * 12)) * phase.dust();
            if (show <= 0.02F) {
                continue;
            }
            // Longer the faster it goes.
            double tail = 0.035 + 0.11 * p * p;
            for (int k = PIECES - 1; k >= 0; k--) {
                double q = Math.max(0, p - tail * k / PIECES);
                double r = end + (far - end) * (1 - q * q);
                double swung = angle + turning * (1.2 * q + 3.4 * q * q * q * q);
                double rise = lift * (1 - q) * (1 - q * 0.5);
                Vec3 flat = one.scale(Math.cos(swung)).add(two.scale(Math.sin(swung)));
                Vec3 at = flat.add(axis.scale(rise)).normalize().scale(r);
                // Faint over the disk, which it would only speckle.
                double clear = Math.clamp(2 * r / (sphere * look.disk() + 0.01) - 1, 0.2, 1);
                // Never over the sphere, in front of it or behind: it stays black.
                if (!covers(eye, at, sphere * 1.12)) {
                    square(
                            out,
                            look,
                            at.subtract(eye),
                            right,
                            up,
                            cell,
                            p,
                            k,
                            show * (float) clear,
                            spark);
                }
            }
        }
    }

    private static void square(
            VertexConsumer out,
            HoleLook look,
            Vec3 at,
            Vec3 right,
            Vec3 up,
            double cell,
            double p,
            int k,
            float show,
            boolean spark) {
        double half = at.length() * cell * (k < 2 ? 0.75 : 0.5);
        // Faint far out, hot close in, and some of them sparks of the second color.
        HoleLook.Colors colors = look.colors();
        int color =
                spark
                        ? colors.accent()
                        : p > 0.8 ? colors.hot() : p > 0.45 ? colors.dustMid() : colors.dustFar();
        float alpha = show * (1 - (float) k / PIECES) * (float) (0.45 + 0.55 * p);
        // Premultiplied, and covering less than it lights, so that it shows by day too.
        float r = (color >> 16 & 255) / 255F * alpha;
        float g = (color >> 8 & 255) / 255F * alpha;
        float b = (color & 255) / 255F * alpha;
        float cover = Math.max(1F / 255, alpha * 0.45F);
        Vec3 x = right.scale(half);
        Vec3 y = up.scale(half);
        vertex(out, at.subtract(x).add(y), r, g, b, cover);
        vertex(out, at.subtract(x).subtract(y), r, g, b, cover);
        vertex(out, at.add(x).subtract(y), r, g, b, cover);
        vertex(out, at.add(x).add(y), r, g, b, cover);
    }

    private static void vertex(VertexConsumer out, Vec3 at, float r, float g, float b, float a) {
        out.addVertex((float) at.x, (float) at.y, (float) at.z).setColor(r, g, b, a);
    }

    // Whether the line of sight through a point passes through the sphere.
    private static boolean covers(Vec3 eye, Vec3 at, double sphere) {
        Vec3 way = at.subtract(eye);
        double t = Math.max(0, -eye.dot(way) / way.lengthSqr());
        return eye.add(way.scale(t)).lengthSqr() < sphere * sphere;
    }

    private static double random(int a, int b) {
        int h = a * 0x27d4eb2d + b * 0x165667b1;
        h = (h ^ (h >>> 15)) * 0x2c1b3c6d;
        h ^= h >>> 13;
        return (h & 0xffff) / 65536.0;
    }
}
