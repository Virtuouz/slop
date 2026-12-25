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
        Vec3 up = right.cross(ahead).normalize();
        up = up.y < 0 ? up.scale(-1) : up;
        double bob = 0.16 * Math.sin(beat);
        Boxes.Frame frame = new Boxes.Frame(foot.add(0, bob, 0), ahead, up, right);
        // What it leaves behind, so that a row reads as a wave of mist with horses in it.
        paint.covering("bula_mist")
                .band(
                        frame.at(-0.6, 1.4, 0),
                        frame.at(-5.5, 0.7, 0),
                        1.7,
                        0.3,
                        Paint.alpha(MIST, 0.55 * seen),
                        Paint.alpha(MIST, 0));
        Paint.Brush brush = paint.covering("bula_horse");
        int body = Paint.alpha(0xFFFFFFFF, seen);
        int shade = Paint.alpha(0xFFC3D0DC, seen);
        int dark = Paint.alpha(0xFF8496A8, seen);
        double rock = 0.13 * Math.sin(beat);
        // Chest, belly and croup, the chest the deepest.
        Boxes.box(brush, frame, new Vec3(0.62, 1.72, 0), 0.95, 1.02, 0.86, rock, body);
        Boxes.box(brush, frame, new Vec3(-0.1, 1.74, 0), 0.95, 0.8, 0.74, rock, shade);
        Boxes.box(brush, frame, new Vec3(-0.82, 1.78, 0), 0.85, 0.94, 0.84, rock, body);
        // The neck tapers, stretched forward, and the head is long and narrow as a skull.
        Boxes.box(brush, frame, new Vec3(1.2, 2.2, 0), 0.9, 0.66, 0.5, 0.75 + rock, body);
        Boxes.box(brush, frame, new Vec3(1.62, 2.62, 0), 0.75, 0.46, 0.4, 0.75 + rock, shade);
        Boxes.box(brush, frame, new Vec3(2.02, 2.72, 0), 0.6, 0.48, 0.42, -0.4 + rock, body);
        Boxes.box(brush, frame, new Vec3(2.42, 2.52, 0), 0.55, 0.3, 0.3, -0.4 + rock, shade);
        for (int side : new int[] {-1, 1}) {
            Boxes.box(brush, frame, new Vec3(1.8, 3.03, 0.14 * side), 0.12, 0.3, 0.1, 0.3, body);
            // Empty eyes.
            Boxes.box(
                    brush,
                    frame,
                    new Vec3(2.12, 2.76, 0.2 * side),
                    0.14,
                    0.12,
                    0.06,
                    -0.4 + rock,
                    Paint.alpha(0xFF1A222C, seen));
        }
        // Mane and tail stream behind it in locks.
        for (int lock = 0; lock < 4; lock++) {
            double wave = 0.18 * Math.sin(beat * 0.8 - lock);
            Boxes.box(
                    brush,
                    frame,
                    new Vec3(1.5 - 0.3 * lock, 2.95 - 0.24 * lock, 0),
                    0.62,
                    0.22,
                    0.12,
                    -0.25 + wave,
                    dark);
        }
        for (int lock = 0; lock < 3; lock++) {
            double wave = 0.22 * Math.sin(beat * 0.8 - lock);
            Boxes.box(
                    brush,
                    frame,
                    new Vec3(-1.45 - 0.42 * lock, 2 - 0.1 * lock + 0.4 * wave, 0),
                    0.6,
                    0.3 - 0.07 * lock,
                    0.22,
                    0.15 + wave,
                    dark);
        }
        for (int leg = 0; leg < 4; leg++) {
            boolean front = leg < 2;
            double turn = beat + (front ? 0 : 2.3) + (leg % 2) * 0.55;
            double out = leg % 2 == 0 ? 0.27 : -0.27;
            leg(brush, frame, front ? 0.75 : -0.85, out, turn, front, shade, dark);
        }
    }

    /** Two joints: the lower one folds while the leg is on its way forward. */
    private static void leg(
            Paint.Brush brush,
            Boxes.Frame frame,
            double hip,
            double out,
            double turn,
            boolean front,
            int upper,
            int lower) {
        double swing = 0.85 * Math.sin(turn);
        double fold = (front ? -1 : -0.8) * (0.55 + 0.55 * Math.cos(turn));
        double long1 = 0.75;
        double long2 = 0.8;
        double x = hip + Math.sin(swing) * long1;
        double y = 1.45 - Math.cos(swing) * long1;
        Boxes.box(
                brush,
                frame,
                new Vec3((hip + x) / 2, (1.45 + y) / 2, out),
                0.32,
                long1 + 0.1,
                0.28,
                swing,
                upper);
        double low = swing + fold;
        Boxes.box(
                brush,
                frame,
                new Vec3(x + Math.sin(low) * long2 / 2, y - Math.cos(low) * long2 / 2, out),
                0.18,
                long2,
                0.18,
                low,
                lower);
        Boxes.box(
                brush,
                frame,
                new Vec3(x + Math.sin(low) * long2, y - Math.cos(low) * long2, out),
                0.28,
                0.16,
                0.24,
                low,
                lower);
    }
}
