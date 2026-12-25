package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Track;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/**
 * One row of the Pale Cavalcade: lanes of mist that thicken until the horses come, and the horses.
 * They are made of a few boxes and gallop by their age.
 *
 * <p>Shape: {@code x, z} the direction, {@code length}, {@code width} of a lane, {@code lanes},
 * {@code warn} ticks, {@code speed} a tick. It is at the start of the middle of the row.
 */
final class HorsePainter {
    private static final int MIST = 0xFFD2DEE8;
    private static final int EDGE = 0xFF8FA6BC;

    private HorsePainter() {}

    static void paint(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        CompoundTag shape = effect.shape();
        double width = shape.getDouble("width");
        int count = shape.getInt("lanes");
        Vec3 way = new Vec3(shape.getDouble("x"), 0, shape.getDouble("z"));
        Vec3 side = new Vec3(-way.z, 0, way.x).scale(2 * width);
        Track[] lanes =
                WaveShapes.tracks(
                        effect,
                        () -> {
                            Track[] made = new Track[count];
                            for (int i = 0; i < count; i++) {
                                made[i] =
                                        new Track(
                                                effect.level(),
                                                at.add(side.scale(i - (count - 1) / 2.0)),
                                                way,
                                                shape.getDouble("length"));
                            }
                            return made;
                        });
        int warn = shape.getInt("warn");
        double run = Math.max(0, (age - warn) * shape.getDouble("speed"));
        for (int i = 0; i < count; i++) {
            Track lane = lanes[i];
            double end = lane.length();
            if (run >= end) {
                continue;
            }
            double thick = Paint.ease(age, 0, warn);
            WaveShapes.strip(
                    paint,
                    paint.covering("bula_mist"),
                    lane,
                    run,
                    end,
                    width / 2,
                    0,
                    age * 0.12,
                    Paint.alpha(MIST, 0.35 + 0.5 * thick));
            for (int edge : new int[] {-1, 1}) {
                WaveShapes.strip(
                        paint,
                        paint.covering("bula_plain"),
                        lane,
                        run,
                        end,
                        0.07,
                        edge * width / 2,
                        0,
                        Paint.alpha(EDGE, 0.85 * Paint.ease(age, 0, 5)));
            }
            double seen = Paint.ease(age, warn - 5, warn + 2) * (1 - Paint.ease(run, end - 6, end));
            if (seen > 0) {
                Vec3 foot = lane.at(run);
                Vec3 next = lane.at(Math.min(end, run + 1));
                Vec3 ahead =
                        next.subtract(foot).lengthSqr() < 0.01
                                ? way
                                : next.subtract(foot).normalize().lerp(way, 0.5).normalize();
                horse(
                        paint,
                        foot,
                        ahead,
                        age * 0.75 + i * 1.7,
                        seen * (0.25 + 0.75 * paint.clear(foot.add(0, 1.5, 0))));
            }
        }
    }

    /** Boxes in a horse's own frame: ahead, up, right; in blocks. */
    private static void horse(Paint paint, Vec3 foot, Vec3 ahead, double beat, double seen) {
        Vec3 right = new Vec3(-ahead.z, 0, ahead.x).normalize();
        Vec3 up = right.cross(ahead).normalize().scale(-1);
        up = up.y < 0 ? up.scale(-1) : up;
        double bob = 0.12 * Math.sin(beat);
        Frame frame = new Frame(foot.add(0, bob, 0), ahead, up, right);
        Paint.Brush brush = paint.covering("bula_horse");
        int body = Paint.alpha(0xFFFFFFFF, 0.92 * seen);
        int dark = Paint.alpha(0xFF9FB2C4, 0.92 * seen);
        double rock = 0.12 * Math.sin(beat);
        box(brush, frame, new Vec3(0, 1.45, 0), 1.7, 0.72, 0.62, rock, body);
        box(brush, frame, new Vec3(1.05, 2.0, 0), 1.05, 0.42, 0.34, 0.95 + rock, body);
        box(brush, frame, new Vec3(1.62, 2.36, 0), 0.8, 0.34, 0.3, -0.35 + rock, body);
        // Mane and tail stream behind it.
        box(brush, frame, new Vec3(0.75, 2.25, 0), 1.0, 0.3, 0.08, 0.6 + rock, dark);
        box(brush, frame, new Vec3(-1.35, 1.7, 0), 1.1, 0.2, 0.16, -0.2 - rock, dark);
        for (int leg = 0; leg < 4; leg++) {
            boolean front = leg < 2;
            double swing = 0.95 * Math.sin(beat + (front ? 0 : 2.3) + (leg % 2) * 0.55);
            double hip = front ? 0.65 : -0.65;
            double out = leg % 2 == 0 ? 0.2 : -0.2;
            Vec3 middle =
                    new Vec3(hip + Math.sin(swing) * 0.55, 1.15 - Math.cos(swing) * 0.55, out);
            box(brush, frame, middle, 0.17, 1.1, 0.17, swing, dark);
        }
    }

    private record Frame(Vec3 origin, Vec3 ahead, Vec3 up, Vec3 right) {
        Vec3 at(double x, double y, double z) {
            return origin.add(ahead.scale(x)).add(up.scale(y)).add(right.scale(z));
        }
    }

    /** A box turned about its middle in the plane of its run. */
    private static void box(
            Paint.Brush brush,
            Frame frame,
            Vec3 middle,
            double long_,
            double high,
            double wide,
            double turn,
            int color) {
        Vec3[] p = new Vec3[8];
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        for (int i = 0; i < 8; i++) {
            double x = ((i & 1) == 0 ? -0.5 : 0.5) * long_;
            double y = ((i & 2) == 0 ? -0.5 : 0.5) * high;
            double z = ((i & 4) == 0 ? -0.5 : 0.5) * wide;
            p[i] =
                    frame.at(
                            middle.x + x * cos - y * sin,
                            middle.y + x * sin + y * cos,
                            middle.z + z);
        }
        int[][] faces = {
            {2, 3, 1, 0}, {6, 7, 5, 4}, {2, 3, 7, 6}, {0, 1, 5, 4}, {0, 2, 6, 4}, {1, 3, 7, 5}
        };
        for (int[] f : faces) {
            brush.face(p[f[0]], p[f[1]], p[f[2]], p[f[3]], 0, 0, 1, 1, color, color);
        }
    }
}
