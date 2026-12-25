package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Track;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import io.github.virtuouz.slop.bosses.entity.Boss;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/**
 * One way of the crescent. A pale line as wide as the blade fills from its start to its end while
 * it warns; when it is full, the blade is there. It lies almost flat and spins, with a trail behind
 * it.
 *
 * <p>Shape: {@code x, z} the direction, {@code length}, {@code width}, {@code warn} ticks, {@code
 * speed} a tick, {@code waits} if it already hangs at the start.
 */
final class BladePainter {
    private static final int PALE = 0xFFC8D2EC;
    private static final int DEEP = 0xFF6C78AE;
    private static final double CHEST = 1.25;
    private static final int DROP = 6;
    private static final double TILT = Math.toRadians(12);
    private static final int TRAIL = 6;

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
        double left = 1 - Paint.ease(flown, end, end + 8);
        if (left <= 0) {
            return;
        }
        // The line: its edges at once, its middle as time runs out.
        double full = end * Math.min(1, age / warn);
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
                Paint.alpha(DEEP, 0.4));
        if (age < warn - DROP && !shape.getBoolean("waits")) {
            return;
        }
        Vec3 blade = track.at(flown).add(0, CHEST, 0);
        Boss boss = effect.boss();
        if (age < warn && !shape.getBoolean("waits") && boss != null) {
            Vec3 hand = boss.getPosition(partialTick).add(0, 14 * boss.getScale(), 0);
            blade = hand.lerp(blade, Paint.ease(age, warn - DROP, warn));
        }
        double seen = left * (0.35 + 0.65 * paint.clear(blade));
        // Slowly while it hangs there, fast in its flight.
        double spin = age * 0.25 + Math.min(flown, end) * 0.55;
        for (int i = TRAIL; i > 0 && flown > 0; i--) {
            double behind = Math.max(0, flown - i * 0.7);
            disc(
                    paint.covering("bula_crescent"),
                    track.at(behind).add(0, CHEST, 0),
                    half,
                    spin - i * 0.38,
                    WaveShapes.way(track),
                    Paint.alpha(DEEP, 0.3 * seen * (1 - i / 7.0)));
        }
        // Three layers, so that it can be seen from the side too.
        for (int i = -1; i <= 1; i++) {
            disc(
                    paint.covering("bula_crescent"),
                    blade.add(0, i * 0.09, 0),
                    half,
                    spin,
                    WaveShapes.way(track),
                    Paint.alpha(i == 1 ? 0xFFFFFFFF : PALE, seen));
        }
    }

    private static void disc(
            Paint.Brush brush, Vec3 middle, double half, double turn, Vec3 way, int color) {
        Vec3[] corners = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            double angle = turn + Math.PI / 4 + i * Math.PI / 2;
            double ahead = Math.cos(angle) * half * Math.sqrt(2);
            double side = Math.sin(angle) * half * Math.sqrt(2);
            corners[i] =
                    middle.add(
                            way.x * ahead - way.z * side * Math.cos(TILT),
                            side * Math.sin(TILT),
                            way.z * ahead + way.x * side * Math.cos(TILT));
        }
        brush.face(corners[0], corners[1], corners[2], corners[3], 0, 0, 1, 1, color, color);
    }
}
