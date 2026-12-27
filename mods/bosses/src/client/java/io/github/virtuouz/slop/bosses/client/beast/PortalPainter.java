package io.github.virtuouz.slop.bosses.client.beast;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Track;
import io.github.virtuouz.slop.bosses.beast.Ground;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/**
 * An upright black portal, and the lane before it that she will dash down: its edges at once, all
 * of it as time runs out.
 */
final class PortalPainter {
    private static final double OPENS = 9;
    private static final double CLOSES = 9;
    private static final double HALF = 1.7;

    private PortalPainter() {}

    static void paint(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        CompoundTag shape = effect.shape();
        Land land = Land.of(effect);
        Vec3 way = Vec3.directionFromRotation(0, shape.getFloat("yaw"));
        Track track =
                land.once(
                        "lane",
                        () -> Ground.lane(effect.level(), at, way, shape.getDouble("length")));
        int warn = shape.getInt("warn");
        int flight = Math.max(1, shape.getInt("flight"));
        double half = shape.getDouble("width") / 2;
        double left = 1 - Paint.ease(age, warn + flight, warn + flight + 14);
        double length = track.length();
        Paint.Brush plain = paint.covering(Land.PLAIN);
        double full = length * Math.min(1, age / warn);
        if (age < warn) {
            strip(plain, land, track, way, 0, length, -half, half, 0.01, Land.BLACK, 0.4);
            strip(plain, land, track, way, 0, full, -half, half, 0.02, Land.SUN, 0.5);
        } else {
            // Black where she went, and it closes.
            strip(plain, land, track, way, 0, length, -half, half, 0.01, Land.BLACK, 0.8 * left);
        }
        for (int side : new int[] {-1, 1}) {
            double edge = side * (half - 0.07);
            strip(
                    plain,
                    land,
                    track,
                    way,
                    0,
                    length,
                    edge - 0.07,
                    edge + 0.07,
                    0.03,
                    Land.ORANGE,
                    left);
        }
        if (age < warn) {
            arrows(plain, land, track, way, half, age);
        }
        portal(paint, shape, land.on(at, 0), way, age, warn);
    }

    private static void portal(
            Paint paint, CompoundTag shape, Vec3 foot, Vec3 way, float age, int warn) {
        double open =
                Paint.ease(age, 0, OPENS) * (1 - Paint.ease(age, warn + 6, warn + 6 + CLOSES));
        if (open <= 0) {
            return;
        }
        double high = (shape.getDouble("height") + 0.9) * (0.4 + 0.6 * open);
        double wide = HALF * open * (1 + 0.04 * Math.sin(age * 0.5));
        Vec3 right = new Vec3(-way.z, 0, way.x).scale(wide);
        paint.covering("beast_portal")
                .face(
                        foot.subtract(right),
                        foot.add(right),
                        foot.add(right).add(0, high, 0),
                        foot.subtract(right).add(0, high, 0),
                        0,
                        1,
                        1,
                        0,
                        0xFFFFFFFF,
                        0xFFFFFFFF);
        // From its side it would be a line, so fire stands at its edges.
        Paint.Brush flame = paint.covering("beast_flame");
        for (int side : new int[] {-1, 1}) {
            for (int i = 0; i < 2; i++) {
                Vec3 at = foot.add(right.scale(side * (0.75 + 0.3 * i)));
                double tall = high * (0.75 - 0.3 * i) * (0.9 + 0.1 * Math.sin(age * 0.6 + i));
                PoolPainter.upright(paint, flame, at, at.add(0, tall, 0), 0.4, 0xFFFFFFFF);
            }
        }
    }

    /** They run the way that she will come. */
    private static void arrows(
            Paint.Brush brush, Land land, Track track, Vec3 way, double half, float age) {
        Vec3 right = new Vec3(-way.z, 0, way.x);
        int color = Paint.alpha(Land.GOLD, 0.9);
        for (double s = age * 0.25 % 2.5; s < track.length() - 1; s += 2.5) {
            Vec3 tip = track.at(s + 0.8);
            Vec3 behind = track.at(Math.max(0, s + 0.45));
            for (int side : new int[] {-1, 1}) {
                Vec3 out = right.scale(side * half * 0.5);
                Vec3 back = track.at(s).add(out);
                brush.face(
                        land.on(tip, 0.04),
                        land.on(behind, 0.04),
                        land.on(back.subtract(way.scale(0.35)), 0.04),
                        land.on(back, 0.04),
                        0,
                        0,
                        1,
                        1,
                        color,
                        color);
            }
        }
    }

    private static void strip(
            Paint.Brush brush,
            Land land,
            Track track,
            Vec3 way,
            double from,
            double to,
            double left,
            double right,
            double lift,
            int rgb,
            double alpha) {
        Vec3 side = new Vec3(-way.z, 0, way.x);
        int color = Paint.alpha(rgb, alpha);
        int columns = Math.max(1, (int) Math.ceil(right - left));
        for (double s = from; s < to; s++) {
            Vec3 here = track.at(s);
            Vec3 next = track.at(Math.min(to, s + 1));
            for (int i = 0; i < columns; i++) {
                Vec3 a = side.scale(left + (right - left) * i / columns);
                Vec3 b = side.scale(left + (right - left) * (i + 1) / columns);
                brush.face(
                        land.on(here.add(a), lift),
                        land.on(here.add(b), lift),
                        land.on(next.add(b), lift),
                        land.on(next.add(a), lift),
                        0,
                        0,
                        1,
                        1,
                        color,
                        color);
            }
        }
    }
}
