import static java.lang.Math.*;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;
import javax.imageio.ImageIO;

/** From the repository root: java mods/events/art/Moons.java */
class Moons {
    static final Random random = new Random(225);
    static final double[][] field = new double[256][256];

    static {
        for (var row : field) for (int i = 0; i < 256; i++) row[i] = random.nextDouble() * 2 - 1;
    }

    interface Brush {
        int pixel(double x, double y);
    }

    static void paint(String name, int w, int h, Brush brush) throws IOException {
        var image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) image.setRGB(x, y, brush.pixel((x + .5) / w, (y + .5) / h));
        ImageIO.write(
                image,
                "png",
                new File(
                        "mods/events/src/main/resources/assets/slop_events/textures/sky/"
                                + name
                                + ".png"));
    }

    static double limit(double x) {
        return min(1, max(0, x));
    }

    static double curve(double x) {
        x = limit(x);
        return x * x * (3 - 2 * x);
    }

    static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    static double noise(double x, double y) {
        int i = (int) floor(x), j = (int) floor(y);
        double u = curve(x - i);
        return mix(
                mix(field[i & 255][j & 255], field[(i + 1) & 255][j & 255], u),
                mix(field[i & 255][(j + 1) & 255], field[(i + 1) & 255][(j + 1) & 255], u),
                curve(y - j));
    }

    static double rock(double x, double y) {
        return noise(x, y) * .54
                + noise(2 * x, 2 * y) * .26
                + noise(4 * x, 4 * y) * .16
                + noise(8 * x, 8 * y) * .10
                + noise(16 * x, 16 * y) * .07;
    }

    static int channel(double x) {
        return (int) max(0, min(255, x));
    }

    static int ink(double a, double r, double g, double b) {
        return channel(a * 255) << 24 | channel(r) << 16 | channel(g) << 8 | channel(b);
    }

    static double sq(double x) {
        return x * x;
    }

    static double hollow(double x, double y, double w, double h) {
        double d = hypot(x / w, y / h);
        return -curve((1 - d) * 6) * .44 + exp(-sq((d - 1) * 10)) * (.15 + .25 * y / h);
    }

    static int moon(double x, double y, boolean near) {
        double r = hypot(x, y), z = sqrt(max(0, 1 - r * r));
        double a = atan2(y, x), n = rock(x * 5, y * 5);
        if (r > 1 + .004 * n) {
            double ray = rock(cos(a) * 32, sin(a) * 32);
            double haze = curve((1.66 - r) * 1.6) * exp((1 - r) * 4) * (1 + .5 * n + ray * .4);
            return ink(haze * .84, 226, near ? 85 : 38, near ? 38 : 54);
        }
        double u = x / (1 + z * .65), v = y / (1 + z * .65);
        double dust = rock(u * 22, v * 22);
        double t = .62 + .37 * n + .32 * dust + .15 * noise(u * 95, v * 95);
        for (double[] pit : craters) {
            if (abs(u - pit[0]) < pit[2] * 1.4 && abs(v - pit[1]) < pit[2] * 1.4)
                t += .62 * hollow(u - pit[0], v - pit[1], pit[2], pit[2]);
        }
        if (near) {
            // Two broken arcs of mountain shadow and an off-centre basin.
            double b = v + .12 - .08 * dust - .04 * n;
            t +=
                    .65 * hollow(u + .28, b + .01, .23, .108)
                            + .47 * hollow(u - .23, b + .04 + n * .10, .185, .089)
                            + .52 * hollow(u + .06, v - .28 + .17 * n, .12, .1);
            double arch = b - .02 + sq(abs(u) - .25) * 3;
            t -= .48 * exp(-sq(arch * 44)) * curve((.53 - abs(u)) * 9);
            t += .16 * exp(-sq((arch - .06) * 25)) * curve((.45 - abs(u)) * 11);
            t -= .16 * exp(-sq((u + .06 + n * .13) * 15)) * curve(v * 4);
            t *= .72 - .36 * y + .22 * x;
        } else t *= .7 + .4 * z - .24 * x;
        double rim = exp(34 * (r - 1));
        t = floor(limit(t) * 13) / 13;
        return ink(
                1,
                46 + 220 * t + 135 * rim,
                8 + (near ? 158 : 124) * t * t + 92 * rim,
                20 + 85 * t * t + 43 * rim);
    }

    static final double[][] craters = new double[96][3];

    static int cut(double x, double y) {
        double n = rock(9 * x, 12 * y);
        double c = x - .12 * sin(7 * y) - .33 * y - .25 * n;
        double w = curve((1 - abs(y)) * 4) * (.57 + .12 * sin(y * 11) - .14 * y + .17 * n);
        double d = abs(c) - w;
        double glint = exp(-abs(d) * 12);
        double tear = limit(1.2 - d * 2.5);
        if (d > 0) return ink(tear, 195 + 145 * glint, 5 + 179 * glint, 23 + 89 * glint);
        double hole = curve(-d * 6);
        double raw = .65 + .5 * n + .3 * sin(y * 26);
        return ink(1, 255 * (1 - hole) + hole * raw * 60, 12 + 130 * glint, 22 + 55 * glint);
    }

    static int rain(double x, double y) {
        double t = 0;
        for (double[] drop : drops) {
            double length = drop[1];
            if (y > length) continue;
            double spread = .25 + .75 * curve(y * 7);
            double dx =
                    x - drop[0] * spread - .009 * sin(y * 14 + drop[0] * 33) - .04 * (1 - spread);
            double d = abs(dx) / (drop[2] * (1 - .8 * y / length));
            t += exp(-d) * curve((length - y) * 40) * (.64 + .36 * noise(drop[0] * 240, y * 17));
        }
        return ink(t * 1.65 * curve(y * 15), 240 + t * 35, 6 + t * 114, 31 + t * 42);
    }

    static final double[][] drops = new double[23][3];

    static int eclipse(double x, double y) {
        double a = atan2(y, x), r = hypot(x, y), n = rock(x * 9, y * 9);
        double d = r - 1, nerves = rock(58 * cos(a + d * .19), 58 * sin(a + d * .19));
        double limb = exp(-abs(d + .01 * n) * 75);
        if (d < -.013) return ink(1, 9 + 114 * limb, 4 + 12 * limb, 16 + 17 * limb);
        double ray = pow(limit(.52 + nerves), 3);
        double fire = exp(-abs(d) * (11 + 6 * n)) * (.79 + .54 * n) + ray * exp(-abs(d) * 4);
        double crest = exp(-sq((d - .04 - .16 * abs(n)) * 96)) * max(0, n + .2);
        return ink(
                curve((1.68 - r) * 2) * (fire * 1.45 + limb + crest),
                212 + 110 * fire,
                9 + 226 * limb + 23 * fire + 57 * crest,
                35 + 130 * limb);
    }

    public static void main(String[] args) throws IOException {
        for (var c : craters) {
            c[0] = random.nextDouble() * 1.6 - .8;
            c[1] = random.nextDouble() * 1.6 - .8;
            c[2] = .009 + .07 * pow(random.nextDouble(), 3);
        }
        for (var d : drops) {
            d[0] = (random.nextDouble() - .5) * .74;
            d[1] = random.nextDouble() * .76 + .24;
            d[2] = .003 + .014 * random.nextDouble();
        }
        paint("scar", 384, 384, (x, y) -> moon(3.4 * x - 1.7, 3.4 * y - 1.7, false));
        paint("near", 512, 512, (x, y) -> moon(3.4 * x - 1.7, 3.4 * y - 1.7, true));
        paint("cut", 128, 256, (x, y) -> cut(x * 2 - 1, y * 2 - 1));
        paint(
                "drop",
                16,
                64,
                (x, y) -> {
                    double d = hypot((x - .5) * 6, (y - .73) * 4);
                    return ink(
                            exp(-d * d)
                                    + .56
                                            * exp(-abs(x - .5) * 15)
                                            * curve(y * 3)
                                            * curve((1 - y) * 5),
                            255,
                            178 - d * 96,
                            84);
                });
        paint("rain", 128, 256, (x, y) -> rain(x - .5, y));
        paint(
                "echo",
                384,
                384,
                (x, y) -> {
                    double u = x * 3.4 - 1.7, v = y * 3.4 - 1.7;
                    double d = hypot(u, v) - 1, a = atan2(v, u);
                    double n = rock(u * 7, v * 7);
                    double veil = curve(1.1 * sin(3 * a) + n + .18);
                    double thread = exp(-abs(d + .018 * n) * 102);
                    double sparks = curve((rock(u * 32, v * 32) - .29) * 7) * exp(-abs(d) * 13);
                    return ink(veil * (thread + sparks), 255, 70 + 82 * sparks, 57);
                });
        paint("ring", 448, 448, (x, y) -> eclipse(x * 3.4 - 1.7, y * 3.4 - 1.7));
        paint(
                "mist",
                1024,
                192,
                (x, y) -> {
                    double v = y * 9;
                    double n = rock(16 * x, v) + .4 * rock(48 * x, 4 * v);
                    double k = curve((n + .35 - abs(y - .5) * 1.25) * 2.3);
                    double light = .4 + .38 * n + .25 * rock(16 * x, v - .22);
                    double ash = floor(8 * light) * 25;
                    return ink(k * curve(12 * min(x, 1 - x)), ash, ash, ash);
                });
        paint(
                "stars",
                2048,
                384,
                (x, y) -> {
                    double n = rock(16 * x, y * 5);
                    double shine = random.nextDouble();
                    return ink(
                            shine > .995 - n * .005 ? random.nextDouble() : .115 * limit(n),
                            255,
                            255,
                            255);
                });
    }
}
