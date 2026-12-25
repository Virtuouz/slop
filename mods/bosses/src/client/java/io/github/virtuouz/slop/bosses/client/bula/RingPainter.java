package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Track;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/**
 * The rings of Solar Judgment. Light runs inward over the ground until the first goes out. A ring
 * is a low wall of flame, drawn as high as what has to be jumped, with a scorched rim before it.
 *
 * <p>Shape: {@code out} the ticks at which each goes, {@code start}, {@code speed} a tick, {@code
 * reach}, {@code height}.
 */
final class RingPainter {
    private static final int GOLD = 0xFFECA84A;
    private static final int EMBER = 0xFF8C3A14;
    private static final int SPOKES = 48;
    // Of the inward light, before the first ring.
    private static final int INWARD = 26;

    private RingPainter() {}

    static void paint(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        CompoundTag shape = effect.shape();
        double reach = shape.getDouble("reach");
        Track[] spokes =
                WaveShapes.tracks(
                        effect,
                        () -> {
                            Track[] made = new Track[SPOKES];
                            for (int i = 0; i < SPOKES; i++) {
                                double angle = i * Math.PI * 2 / SPOKES;
                                made[i] =
                                        new Track(
                                                effect.level(),
                                                at,
                                                new Vec3(Math.cos(angle), 0, Math.sin(angle)),
                                                reach);
                            }
                            return made;
                        });
        int[] out = shape.getIntArray("out");
        double start = shape.getDouble("start");
        float before = out[0] - age;
        if (before > 0 && before < INWARD) {
            for (int i = 0; i < 3; i++) {
                double radius = start + (reach * 0.6 - start) * before / INWARD + i * 1.6;
                rim(paint, spokes, radius, 0.35, Paint.alpha(GOLD, 0.65 - 0.2 * i));
            }
        }
        for (int tick : out) {
            double radius = start + (age - tick) * shape.getDouble("speed");
            if (age < tick || radius > reach) {
                continue;
            }
            double left = 1 - Paint.ease(radius, reach - 3, reach);
            rim(paint, spokes, radius, 0.45, Paint.alpha(EMBER, 0.7 * left));
            wall(paint, spokes, radius, shape.getDouble("height") * 1.1, age, left);
        }
    }

    private static Vec3 on(Track[] spokes, int i, double radius) {
        return spokes[Math.floorMod(i, spokes.length)].at(radius);
    }

    private static void rim(Paint paint, Track[] spokes, double radius, double half, int color) {
        Paint.Brush plain = paint.covering("bula_plain");
        Vec3 up = new Vec3(0, 0.08, 0);
        for (int i = 0; i < spokes.length; i++) {
            plain.face(
                    on(spokes, i, radius - half).add(up),
                    on(spokes, i + 1, radius - half).add(up),
                    on(spokes, i + 1, radius + half).add(up),
                    on(spokes, i, radius + half).add(up),
                    0,
                    0,
                    1,
                    1,
                    color,
                    color);
        }
    }

    private static void wall(
            Paint paint, Track[] spokes, double radius, double high, float age, double left) {
        Paint.Brush fire = paint.covering("bula_fire");
        // Whole pictures around, so that it closes; they flicker by sliding.
        double around = Math.max(1, Math.round(radius * Math.PI * 2 / 4)) / (double) spokes.length;
        double slide = Math.floor(age / 2) * 0.23;
        Vec3 up = new Vec3(0, high, 0);
        for (int i = 0; i < spokes.length; i++) {
            Vec3 a = on(spokes, i, radius);
            Vec3 b = on(spokes, i + 1, radius);
            int color = Paint.alpha(-1, left * (0.3 + 0.7 * paint.clear(a, b)));
            fire.face(
                    a.add(up),
                    b.add(up),
                    b,
                    a,
                    i * around + slide,
                    0,
                    (i + 1) * around + slide,
                    1,
                    color,
                    color);
        }
    }
}
