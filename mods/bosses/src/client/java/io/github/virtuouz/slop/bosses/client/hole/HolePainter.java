package io.github.virtuouz.slop.bosses.client.hole;

import io.github.virtuouz.slop.bosses.hole.HoleLook;
import io.github.virtuouz.slop.bosses.hole.HolePhase;
import io.github.virtuouz.slop.bosses.hole.Lens;
import java.util.stream.IntStream;

/**
 * Paints a black hole as it is seen: for each of a grid of coarse pixels, the path of the light
 * that reaches the eye there is followed back, round the hole, to the disk, the sphere or the sky.
 * So the far side of the disk shows over and under the sphere from wherever it is looked at.
 *
 * <p>The colors are premultiplied by their alpha: an alpha near 0 adds light, 1 covers.
 */
final class HolePainter {
    // The inner edge of the disk, in horizon radii: a little inside what the sphere looks like.
    private static final double INNER = 3;
    // How fast the disk goes at its inner edge, as a share of the speed of light.
    private static final double BETA = 0.42;
    // Radians a second at the inner edge, at speed 1.
    private static final double TURN = 1.3;
    private static final int LANES = 22;
    // How far above the disk's plane, as a sine, the eye is taken to be at least.
    private static final double THIN = 0.05;
    private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

    /** The grid and where its pixels look. Vectors are in the world's axes. */
    static final class View {
        int width;
        int height;
        // From the hole's middle to the eye, in blocks.
        double eyeX;
        double eyeY;
        double eyeZ;
        // The direction of pixel (i, j) is base + i * right + j * down, of any length.
        double baseX;
        double baseY;
        double baseZ;
        double rightX;
        double rightY;
        double rightZ;
        double downX;
        double downY;
        double downZ;
    }

    /** ABGR, row by row. */
    int[] pixels = new int[0];

    /** How far along its ray each pixel's nearest thing is, in blocks. */
    float[] depth = new float[0];

    private float[] light = new float[0];
    private float[] blurred = new float[0];

    // Set for each picture.
    private View view;
    private HoleLook look;
    private HolePhase phase;
    private double seconds;
    private double softness;
    private double scale;
    private double extent;
    private double eyeDistance;
    private double outer;
    private double pixelAngle;
    private double axisX;
    private double axisY;
    private double axisZ;
    private double oneX;
    private double oneY;
    private double oneZ;
    private double twoX;
    private double twoY;
    private double twoZ;
    private double vX;
    private double vY;
    private double vZ;
    private final float[][] ramp = new float[5][];
    private float[] accent;
    // Of each lane of the disk: how far it has turned, how many clumps it has, how bright it is.
    private final double[] laneTurned = new double[LANES + 1];
    private final int[] laneClumps = new int[LANES + 1];
    private final double[] laneOwn = new double[LANES + 1];

    /** How far from the middle of a hole anything of it is painted, in blocks. */
    static double extent(HoleLook look) {
        return look.radius() * Math.max(look.disk() * 1.15, 5);
    }

    /**
     * @param flashes from 1, the glows as they are, down for players who hide flashes
     */
    void paint(View of, HoleLook with, HolePhase now, double at, double flashes) {
        view = of;
        look = with;
        phase = now;
        seconds = at;
        softness = flashes;
        int size = of.width * of.height;
        if (pixels.length < size) {
            pixels = new int[size];
            depth = new float[size];
            light = new float[size * 3];
            blurred = new float[size * 3];
        }
        HoleLook.Colors colors = look.colors();
        ramp[0] = color(colors.cool(), colors.lift());
        ramp[1] = color(colors.cool(), 1);
        ramp[2] = color(colors.mid(), 1);
        ramp[3] = color(colors.hot(), 1);
        // Nearly white, still with a touch of the hottest color.
        ramp[4] =
                new float[] {
                    0.3F * ramp[3][0] + 0.7F, 0.3F * ramp[3][1] + 0.7F, 0.3F * ramp[3][2] + 0.7F
                };
        accent = color(colors.accent(), 1);

        eyeDistance = Math.sqrt(of.eyeX * of.eyeX + of.eyeY * of.eyeY + of.eyeZ * of.eyeZ);
        vX = of.eyeX / eyeDistance;
        vY = of.eyeY / eyeDistance;
        vZ = of.eyeZ / eyeDistance;
        scale = look.radius() * Math.max(phase.sphere(), 0.001) / Lens.SHADOW;
        extent = extent(with);
        outer = INNER + (look.disk() * Lens.SHADOW - INNER) * phase.disk();
        var axis = look.axis();
        axisX = axis.x;
        axisY = axis.y;
        axisZ = axis.z;
        // Any two directions across the disk, the second a quarter turn on from the first.
        boolean flat = Math.abs(axisY) > 0.9;
        oneX = flat ? 0 : axisZ;
        oneY = flat ? -axisZ : 0;
        oneZ = flat ? axisY : -axisX;
        double length = Math.sqrt(oneX * oneX + oneY * oneY + oneZ * oneZ);
        oneX /= length;
        oneY /= length;
        oneZ /= length;
        twoX = axisY * oneZ - axisZ * oneY;
        twoY = axisZ * oneX - axisX * oneZ;
        twoZ = axisX * oneY - axisY * oneX;
        for (int lane = 0; lane <= LANES; lane++) {
            turnLane(lane);
        }
        double middle = length(of.width / 2.0, of.height / 2.0);
        pixelAngle =
                Math.sqrt(of.rightX * of.rightX + of.rightY * of.rightY + of.rightZ * of.rightZ)
                        / middle;

        IntStream.range(0, of.height).parallel().forEach(this::row);
        bloom();
        IntStream.range(0, of.height).parallel().forEach(this::finish);
    }

    private double length(double i, double j) {
        double x = view.baseX + i * view.rightX + j * view.downX;
        double y = view.baseY + i * view.rightY + j * view.downY;
        double z = view.baseZ + i * view.rightZ + j * view.downZ;
        return Math.sqrt(x * x + y * y + z * z);
    }

    /** What the light has gathered on its way, front to back. */
    private static final class Ray {
        float red;
        float green;
        float blue;
        float alpha;
        // The share that goes into the glow round bright things.
        float bright;

        void clear() {
            red = green = blue = alpha = bright = 0;
        }

        /** Something behind what is there already. The color is premultiplied. */
        void under(float r, float g, float b, float a) {
            float through = 1 - alpha;
            red += r * through;
            green += g * through;
            blue += b * through;
            alpha += a * through;
        }
    }

    private void row(int j) {
        Ray ray = new Ray();
        for (int i = 0; i < view.width; i++) {
            int at = j * view.width + i;
            ray.clear();
            trace(at, i + 0.5, j + 0.5, ray);
            float[] out = light;
            out[at * 3] = ray.red * ray.bright;
            out[at * 3 + 1] = ray.green * ray.bright;
            out[at * 3 + 2] = ray.blue * ray.bright;
            pixels[at] = pack(ray.red, ray.green, ray.blue, ray.alpha);
        }
    }

    private void trace(int at, double i, double j, Ray ray) {
        double x = view.baseX + i * view.rightX + j * view.downX;
        double y = view.baseY + i * view.rightY + j * view.downY;
        double z = view.baseZ + i * view.rightZ + j * view.downZ;
        double norm = 1 / Math.sqrt(x * x + y * y + z * z);
        x *= norm;
        y *= norm;
        z *= norm;
        double along = -(x * vX + y * vY + z * vZ);
        double eX = x + along * vX;
        double eY = y + along * vY;
        double eZ = z + along * vZ;
        double sine = Math.sqrt(eX * eX + eY * eY + eZ * eZ);
        if (sine < 1.0E-9) {
            eX = oneX;
            eY = oneY;
            eZ = oneZ;
            double dot = eX * vX + eY * vY + eZ * vZ;
            eX -= dot * vX;
            eY -= dot * vY;
            eZ -= dot * vZ;
            sine = Math.sqrt(eX * eX + eY * eY + eZ * eZ);
            eX /= sine;
            eY /= sine;
            eZ /= sine;
            sine = 0;
        } else {
            eX /= sine;
            eY /= sine;
            eZ /= sine;
        }
        depth[at] = (float) eyeDistance;
        // Past everything that is drawn: most of the grid's corners, so they cost nothing.
        if (along > 0 && eyeDistance * sine > extent) {
            return;
        }
        glows(along > 0 ? eyeDistance * sine : Double.MAX_VALUE, ray);
        if (phase.sphere() < 0.02F) {
            return;
        }

        Lens lens = Lens.get();
        double d = eyeDistance / scale;
        if (d < 1.05) {
            ray.under(0, 0, 0, 1);
            return;
        }
        double b = d * sine / Math.sqrt(1 - 1 / d);
        // Coming nearer, the ray is followed on from where the eye is on it; going away, back.
        int way = along > 0 ? 1 : -1;
        double from = lens.angleAt(Math.max(b, 1.0E-3), 1 / d);
        boolean captured = way > 0 && b < Lens.SHADOW;
        if (captured && d > Lens.SHADOW) {
            double across = d * sine;
            if (across < Lens.SHADOW) {
                depth[at] =
                        (float)
                                ((d * along
                                                - Math.sqrt(
                                                        Lens.SHADOW * Lens.SHADOW
                                                                - across * across))
                                        * scale);
            }
        }

        double nv = axisX * vX + axisY * vY + axisZ * vZ;
        // Seen exactly from its side the disk would be a hair, so it is never quite that.
        nv = Math.copySign(Math.max(Math.abs(nv), THIN), nv);
        double ne = axisX * eX + axisY * eY + axisZ * eZ;
        // Where the ray's plane cuts the disk's: at this angle, and every half turn after.
        double cross = Math.atan2(-nv, ne);
        if (cross <= 0) {
            cross += Math.PI;
        }
        boolean rung = !(way > 0 && b >= Lens.SHADOW);
        boolean solid = false;
        for (int hit = 0; hit < 3 && ray.alpha < 0.98F && outer > INNER + 0.05; hit++) {
            double angle = cross + hit * Math.PI;
            double psi = from + way * angle;
            float u = lens.u(b, psi);
            if (u == Lens.GONE || u == Lens.FALLEN) {
                break;
            }
            // The ring is the light that has been round, so it lies behind the direct view.
            if (hit > 0 && !rung) {
                ring(b, d, eX, eY, eZ, ray);
                rung = true;
            }
            double r = 1 / (double) u;
            if (r < INNER || r > outer) {
                continue;
            }
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double px = cos * vX + sin * eX;
            double py = cos * vY + sin * eY;
            double pz = cos * vZ + sin * eZ;
            // The direction the light leaves the disk in, towards the eye.
            float next = lens.u(b, psi + way * 0.02);
            double slope = next == Lens.GONE || next == Lens.FALLEN ? 0 : (next - u) / 0.02;
            double dr = -slope / ((double) u * u);
            double tx = -(dr * px + r * (-sin * vX + cos * eX));
            double ty = -(dr * py + r * (-sin * vY + cos * eY));
            double tz = -(dr * pz + r * (-sin * vZ + cos * eZ));
            double t = 1 / Math.max(1.0E-6, Math.sqrt(tx * tx + ty * ty + tz * tz));
            // Which way the disk goes there: round the axis.
            double mx = axisY * pz - axisZ * py;
            double my = axisZ * px - axisX * pz;
            double mz = axisX * py - axisY * px;
            double toward = (mx * tx + my * ty + mz * tz) * t * Math.signum(look.speed());
            double turned =
                    Math.atan2(
                            px * twoX + py * twoY + pz * twoZ, px * oneX + py * oneY + pz * oneZ);
            boolean first = ray.alpha < 0.5F;
            disk(r, turned, toward, hit, ray);
            if (first && ray.alpha >= 0.5F) {
                solid = true;
                double hx = r * scale * px - view.eyeX;
                double hy = r * scale * py - view.eyeY;
                double hz = r * scale * pz - view.eyeZ;
                depth[at] = (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
            }
        }
        if (!rung) {
            ring(b, d, eX, eY, eZ, ray);
        }
        if (captured) {
            ray.under(0, 0, 0, Math.min(1, phase.sphere() * 4));
        } else if (way > 0 && !solid) {
            // The sky round the hole is darkened, as if it swallowed the light there too.
            double reach = look.disk() * Lens.SHADOW * 1.15;
            double near = Math.clamp(1 - (b - Lens.SHADOW) / (reach - Lens.SHADOW), 0, 1);
            double close = Math.exp(-(b - Lens.SHADOW) / 0.9);
            float dark = (float) ((0.72 * near * Math.sqrt(near) + 0.28 * close) * phase.sphere());
            ray.under(0, 0, 0, dark);
        }
    }

    private void disk(double r, double turned, double toward, int hit, Ray ray) {
        double x = (r - INNER) / (look.disk() * Lens.SHADOW - INNER);
        double edge = Math.clamp((outer - r) / Math.max(0.3, (outer - INNER) * 0.3), 0, 1);
        double lane = Math.pow(x, 0.75) * LANES;
        int index = (int) lane;
        double between = lane - index;
        between = Math.clamp((between - 0.3) / 0.4, 0, 1);
        double streak = streak(index, turned);
        streak += (streak(index + 1, turned) - streak) * between;

        double beta = BETA * Math.sqrt(INNER / r);
        double doppler = Math.sqrt(1 - beta * beta) / (1 - beta * toward);
        double boost = doppler * doppler * doppler;
        double heat = 0.16 + 1.05 * (1 - x) * (1 - x) * (1 - x);
        double value = heat * streak * Math.pow(boost, 0.8);
        // A hard bright lip at the inner edge.
        if (x < 0.03) {
            value += 0.35 * doppler;
        }
        value *= phase.glow();
        double alpha = Math.clamp((0.8 + 0.5 * streak) * (1.35 - 0.75 * x), 0, 1) * edge;
        alpha *= Math.clamp(0.7 + 0.3 * boost, 0.75, 1);
        if (hit > 0) {
            value *= 0.9;
        }
        float[] c = shade(value);
        // A thin lip of the second color along the inner edge.
        float lip =
                (float) Math.clamp((0.055 - x) / 0.025, 0, 1) * 0.8F * look.colors().accentAmount();
        if (lip > 0) {
            float lit = (float) Math.min(value, 1.1);
            for (int i = 0; i < 3; i++) {
                c[i] += (accent[i] * lit - c[i]) * lip;
            }
        }
        float a = (float) Math.clamp(alpha * phase.glow(), 0, 1);
        // Very bright parts shine past their own cover.
        float over = (float) Math.clamp(value - 0.75, 0, 0.6) * (float) edge * 0.5F;
        float share = (float) Math.clamp((value - 0.45) * 1.2, 0, 1);
        ray.bright = Math.max(ray.bright, share * (1 - ray.alpha));
        ray.under(c[0] * (a + over), c[1] * (a + over), c[2] * (a + over), a);
    }

    // Lanes turn as a whole, the inner ones faster, so the pattern never winds itself up however
    // long the hole stays.
    private void turnLane(int lane) {
        double x = Math.pow((lane + 0.5) / LANES, 1 / 0.75);
        double r = INNER + x * (look.disk() * Lens.SHADOW - INNER);
        double rate = Math.pow(INNER / r, 1.5);
        double turned =
                look.speed() * seconds + Math.signum(look.speed()) * phase.spin() / Math.sqrt(rate);
        laneTurned[lane] =
                -TURN * rate * turned / (2 * Math.PI) + hash(lane, 7) * 0.35 + lane * 0.11;
        laneClumps[lane] = 3 + (int) (hash(lane, 3) * 4);
        laneOwn[lane] = 0.45 + 0.85 * hash(lane, 11);
    }

    // How bright one lane of the disk is at an angle now.
    private double streak(int lane, double angle) {
        double turns = angle / (2 * Math.PI) + laneTurned[lane];
        int clumps = laneClumps[lane];
        double broad = noise(lane, turns * clumps, clumps);
        double fine = noise(lane + 64, turns * clumps * 4, clumps * 4);
        return laneOwn[lane] * (0.1 + 1.3 * broad * broad + 0.8 * fine * fine);
    }

    private static double noise(int row, double at, int period) {
        int i = (int) Math.floor(at);
        double f = at - i;
        f = f * f * (3 - 2 * f);
        double from = hash(row, Math.floorMod(i, period));
        double to = hash(row, Math.floorMod(i + 1, period));
        return from + (to - from) * f;
    }

    private static double hash(int a, int b) {
        int h = a * 0x27d4eb2d + b * 0x165667b1;
        h = (h ^ (h >>> 15)) * 0x2c1b3c6d;
        h ^= h >>> 13;
        return (h & 0xffff) / 65535.0;
    }

    // The thin bright ring round the sphere: light that has gone most of the way round.
    private void ring(double b, double d, double eX, double eY, double eZ, Ray ray) {
        double width = Math.max(0.09, 1.1 * pixelAngle * d);
        double past = (b - Lens.SHADOW) / width;
        if (past < 0 || past > 2.5) {
            return;
        }
        double side =
                (axisX * (eY * vZ - eZ * vY)
                                + axisY * (eZ * vX - eX * vZ)
                                + axisZ * (eX * vY - eY * vX))
                        * Math.signum(look.speed());
        double value = (past < 1 ? 1.08 + 0.4 * side : 0.55 + 0.25 * side) * phase.glow();
        float a = (float) ((past < 1 ? 1 : 0.55 * (1 - (past - 1) / 1.5)) * phase.glow());
        a = Math.clamp(a, 0, 1);
        float[] c = shade(value);
        ray.bright = Math.max(ray.bright, (past < 1 ? 0.8F : 0) * (1 - ray.alpha));
        ray.under(c[0] * a, c[1] * a, c[2] * a, a);
    }

    // The light that gathers where it opens and the glow where it ends, in front of all else.
    private void glows(double across, Ray ray) {
        if (phase.point() <= 0 && phase.flare() <= 0 || across == Double.MAX_VALUE) {
            return;
        }
        double r = across / look.radius();
        double point = phase.point() * (1.3 * Math.exp(-r * r / 0.03) + 0.45 * Math.exp(-r / 0.4));
        double flare =
                phase.flare()
                        * (1.0 * Math.exp(-r * r / 0.5) + 0.55 * Math.exp(-r / 0.9))
                        * softness;
        double value = point + flare;
        if (value < 0.02) {
            return;
        }
        float[] c = shade(value);
        float add = (float) Math.min(1, value);
        ray.bright = (float) Math.min(1, value);
        ray.red += c[0] * add;
        ray.green += c[1] * add;
        ray.blue += c[2] * add;
        ray.alpha += add * 0.5F;
    }

    private float[] shade(double value) {
        double at = Math.clamp(value, 0, 1.5);
        double[] stops = {0, 0.22, 0.55, 0.95, 1.4};
        int i = 0;
        while (i < 3 && at > stops[i + 1]) {
            i++;
        }
        float t = (float) Math.clamp((at - stops[i]) / (stops[i + 1] - stops[i]), 0, 1);
        float[] a = ramp[i];
        float[] b = ramp[i + 1];
        return new float[] {
            a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t
        };
    }

    private static float[] color(int rgb, float share) {
        return new float[] {
            (rgb >> 16 & 255) / 255F * share,
            (rgb >> 8 & 255) / 255F * share,
            (rgb & 255) / 255F * share
        };
    }

    // The bright parts spread a little, which makes them look as bright as they are.
    private void bloom() {
        double radius = look.radius() * phase.sphere() / eyeDistance / pixelAngle * 0.22;
        int spread = (int) Math.clamp(Math.max(radius, 6 * (phase.point() + phase.flare())), 2, 14);
        blur(light, blurred, spread, true);
        blur(blurred, light, spread, false);
        blur(light, blurred, spread / 2 + 1, true);
        blur(blurred, light, spread / 2 + 1, false);
    }

    private void blur(float[] from, float[] to, int spread, boolean sideways) {
        int width = view.width;
        int height = view.height;
        int lines = sideways ? height : width;
        int length = sideways ? width : height;
        int step = (sideways ? 1 : width) * 3;
        float share = 1F / (2 * spread + 1);
        IntStream.range(0, lines)
                .parallel()
                .forEach(line -> {
                    int start = (sideways ? line * width : line) * 3;
                    for (int c = 0; c < 3; c++) {
                        float sum = 0;
                        for (int i = 0; i < Math.min(spread, length); i++) {
                            sum += from[start + i * step + c];
                        }
                        for (int i = 0; i < length; i++) {
                            if (i + spread < length) {
                                sum += from[start + (i + spread) * step + c];
                            }
                            if (i - spread - 1 >= 0) {
                                sum -= from[start + (i - spread - 1) * step + c];
                            }
                            to[start + i * step + c] = sum * share;
                        }
                    }
                });
    }

    // Adds the glow and cuts the colors into steps, dithered, for the look of pixel art.
    private void finish(int j) {
        for (int i = 0; i < view.width; i++) {
            int at = j * view.width + i;
            int packed = pixels[at];
            float red = (packed & 255) / 255F;
            float green = (packed >> 8 & 255) / 255F;
            float blue = (packed >> 16 & 255) / 255F;
            float alpha = (packed >>> 24) / 255F;
            // Nothing glows over the middle of the sphere, so that it stays black.
            boolean black = alpha > 0.99F && red + green + blue < 0.01F;
            float glow = black ? 0 : 0.7F;
            // The glow has the disk's color rather than the white of its brightest parts.
            red += light[at * 3] * glow * (0.5F + 0.5F * ramp[2][0]);
            green += light[at * 3 + 1] * glow * (0.5F + 0.5F * ramp[2][1]);
            blue += light[at * 3 + 2] * glow * (0.5F + 0.5F * ramp[2][2]);
            float dither = (BAYER[(j & 3) * 4 + (i & 3)] + 0.5F) / 16;
            red = step(red, dither, 18);
            green = step(green, dither, 18);
            blue = step(blue, dither, 18);
            alpha = step(alpha, dither, 32);
            // An alpha of exactly 0 is thrown away, with the light in it.
            if (alpha == 0 && red + green + blue > 0) {
                alpha = 1F / 255;
            }
            pixels[at] = pack(red, green, blue, alpha);
        }
    }

    private static float step(float value, float dither, int steps) {
        return Math.min(1, (int) (value * steps + dither) / (float) steps);
    }

    private static int pack(float red, float green, float blue, float alpha) {
        return byteOf(alpha) << 24 | byteOf(blue) << 16 | byteOf(green) << 8 | byteOf(red);
    }

    private static int byteOf(float value) {
        return (int) (Math.clamp(value, 0, 1) * 255 + 0.5F);
    }
}
