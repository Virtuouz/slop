package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Track;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import io.github.virtuouz.slop.bosses.entity.Boss;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/**
 * One way of the crescent. A pale line as wide as the blade fills from its start to its end while
 * it warns; when it is full, the blade is there: a sickle of moonlight that leans into its flight.
 * Its middle cuts the ground, and its horns rise at the edges of the lane, so it fills exactly what
 * is deadly and is seen from the ground as well as from above.
 *
 * <p>Shape: {@code x, z} the direction, {@code length}, {@code width}, {@code warn} ticks, {@code
 * speed} a tick, {@code waits} if it already hangs at the start.
 */
final class BladePainter {
    private static final int PALE = 0xFFC8D2EC;
    private static final int DEEP = 0xFF6C78AE;
    private static final int EDGE = 0xFFE6EEFF;
    private static final int NIGHT = 0xFF141828;
    private static final int DROP = 6;
    private static final int TRAIL = 9;

    // The sickle: how far it is bent, how high its horns are and how deep its middle, in blocks,
    // and how much it leans back.
    private static final double OPEN = Math.toRadians(82);
    private static final double HORNS = 3.6;
    private static final double DEEPEST = 1.5;
    private static final double LEAN = 0.55;
    private static final int STEPS = 18;

    /** Ticks until the cut in the ground has closed. */
    private static final double CLOSES = 26;

    private BladePainter() {}

    static void paint(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        CompoundTag shape = effect.shape();
        Track track =
                WaveShapes.tracks(
                        effect,
                        () ->
                                new Track[] {
                                    new Track(
                                            effect.level(),
                                            at,
                                            new Vec3(shape.getDouble("x"), 0, shape.getDouble("z")),
                                            shape.getDouble("length"))
                                })[0];
        double half = shape.getDouble("width") / 2;
        int warn = shape.getInt("warn");
        double flown = Math.max(0, (age - warn) * shape.getDouble("speed"));
        double end = track.length();
        // The line: its edges at once, its middle as time runs out.
        // On its way back it comes from behind them: all of the lane lights up, so that they see it
        // before them too.
        boolean back = shape.getBoolean("waits");
        double full = back ? end : end * Math.min(1, age / warn);
        double lit = back ? 0.2 + 0.45 * Paint.ease(age, 0, warn) : 0.4;
        Paint.Brush plain = paint.covering("bula_plain");
        double rest = Math.min(end, flown);
        for (int side : new int[] {-1, 1}) {
            WaveShapes.strip(
                    paint,
                    plain,
                    track,
                    rest,
                    end,
                    0.09,
                    side * half,
                    0,
                    Paint.alpha(PALE, 0.9 * Paint.ease(age, 0, 4)));
        }
        WaveShapes.strip(
                paint,
                plain,
                track,
                rest,
                Math.max(rest, full),
                half,
                0,
                0,
                Paint.alpha(back ? PALE : DEEP, lit));
        if (flown > 0) {
            cut(paint, track, Math.min(end, flown), age, warn, shape.getDouble("speed"));
        }
        if (age < warn - DROP && !back || flown > end + 1) {
            return;
        }
        Vec3 way = WaveShapes.way(track);
        Vec3 blade = track.at(Math.min(end, flown));
        double size = 1;
        Boss boss = effect.boss();
        if (back && age < warn) {
            // It hangs where it came to, and its light grows: from behind, that is the warning.
            double grows = Paint.ease(age, 0, warn);
            blade = blade.add(0, 0.9 * (1 - Paint.ease(age, warn - 4, warn)), 0);
            Vec3 heart = blade.add(0, 1.6, 0);
            double near = paint.clear(heart);
            paint.glowing("bula_glow")
                    .sprite(heart, 2 + 4 * grows, Paint.light(DEEP, (0.35 + 0.5 * grows) * near));
            for (int side : new int[] {-1, 1}) {
                Vec3 horn = blade.add(-way.z * side * half, 0, way.x * side * half);
                paint.glowing("bula_glow")
                        .band(
                                horn,
                                horn.add(0, 5 + 9 * grows, 0),
                                0.7,
                                0.1,
                                Paint.light(PALE, 0.65 * grows * paint.clear(horn)),
                                Paint.light(PALE, 0));
            }
        } else if (age < warn && boss != null) {
            Vec3 hand = boss.getPosition(partialTick).add(0, 14 * boss.getScale(), 0);
            size = Paint.ease(age, warn - DROP, warn);
            blade = hand.lerp(blade, size);
            size = 0.4 + 0.6 * size;
        }
        for (int i = TRAIL; i > 0 && flown > 0; i--) {
            double behind = flown - i * 1.2;
            if (behind > 0) {
                Vec3 past = track.at(behind);
                double weak = Math.pow(1 - i / (TRAIL + 1.0), 1.5);
                sickle(
                        paint,
                        past,
                        way,
                        half,
                        size,
                        0.4 * weak * (0.2 + 0.8 * paint.clear(past.add(0, 1.2, 0))),
                        false);
            }
        }
        sickle(paint, blade, way, half, size, 0.3 + 0.7 * paint.clear(blade.add(0, 1.2, 0)), true);
    }

    /** A dark cut with light in it stays in the ground, and closes. */
    private static void cut(
            Paint paint, Track track, double to, float age, int warn, double speed) {
        Paint.Brush plain = paint.covering("bula_plain");
        for (double s = 0; s < to; s += 2) {
            double left = 1 - Paint.ease(age - warn - s / speed, 4, CLOSES);
            if (left <= 0) {
                continue;
            }
            double end = Math.min(to, s + 2);
            WaveShapes.strip(
                    paint, plain, track, s, end, 0.3 * left, 0, 0, Paint.alpha(NIGHT, 0.75));
            WaveShapes.strip(
                    paint, plain, track, s, end, 0.1 * left, 0, 0, Paint.alpha(EDGE, 0.9 * left));
        }
    }

    /**
     * @param foot where its middle touches the ground
     * @param whole with its body, not only the light of its edge
     */
    private static void sickle(
            Paint paint,
            Vec3 foot,
            Vec3 way,
            double half,
            double size,
            double seen,
            boolean whole) {
        Vec3 right = new Vec3(-way.z, 0, way.x).scale(size);
        Vec3 lean = new Vec3(-way.x * LEAN, 1, -way.z * LEAN).normalize().scale(size);
        Vec3 thick = right.cross(lean).normalize();
        Vec3[][] rows = new Vec3[STEPS + 1][];
        for (int i = 0; i <= STEPS; i++) {
            double angle = (2.0 * i / STEPS - 1) * OPEN;
            double full = Math.pow(Math.cos(angle / OPEN * Math.PI / 2), 0.7);
            double out = Math.sin(angle) / Math.sin(OPEN) * half;
            double high = (1 - Math.cos(angle)) / (1 - Math.cos(OPEN)) * HORNS;
            Vec3 edge = foot.add(right.scale(out)).add(lean.scale(high + 0.05));
            Vec3 back = edge.add(right.scale(-out * 0.16 * full)).add(lean.scale(DEEPEST * full));
            Vec3 ridge = edge.lerp(back, 0.4);
            Vec3 bulge = thick.scale(0.22 * full * size);
            Vec3 light = edge.add(edge.subtract(ridge).scale(0.35));
            rows[i] =
                    new Vec3[] {edge, ridge.add(bulge), ridge.subtract(bulge), back, light, ridge};
        }
        // One brush after the other: a second one ends what the first began.
        Paint.Brush body = paint.covering(whole ? "bula_blade" : "bula_plain");
        int bright = Paint.alpha(0xFFFFFFFF, seen);
        int dark = Paint.alpha(PALE, 0.9 * seen);
        for (int i = 0; i < STEPS; i++) {
            Vec3[] a = rows[i];
            Vec3[] b = rows[i + 1];
            double u = (double) i / STEPS;
            double v = (i + 1.0) / STEPS;
            if (whole) {
                for (int side = 1; side <= 2; side++) {
                    body.face(a[0], b[0], b[side], a[side], u, 0, v, 0.4, bright, bright);
                    body.face(a[side], b[side], b[3], a[3], u, 0.4, v, 1, bright, dark);
                }
            } else {
                int weak = Paint.alpha(DEEP, 0.15 * seen);
                body.face(a[0], b[0], b[5], a[5], 0, 0, 1, 1, Paint.alpha(EDGE, seen), weak);
            }
        }
        if (whole) {
            // The thick bright edge, and its light around it.
            Paint.Brush glow = paint.glowing("bula_plain");
            int shine = Paint.light(EDGE, 0.55 * seen);
            for (int i = 0; i < STEPS; i++) {
                Vec3[] a = rows[i];
                Vec3[] b = rows[i + 1];
                glow.face(a[0], b[0], b[4], a[4], 0, 0, 1, 1, shine, Paint.light(EDGE, 0));
            }
        }
    }
}
