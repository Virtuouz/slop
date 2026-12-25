package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Track;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/**
 * One row of the Pale Cavalcade: lanes of mist that thicken until the horses come, and the horses.
 * They gallop by their age, each at its own beat.
 *
 * <p>Shape: {@code x, z} the direction, {@code length}, {@code width} of a lane, {@code lanes},
 * {@code warn} ticks, {@code speed} a tick. It is at the start of the middle of the row.
 */
final class HorsePainter {
    private static final int MIST = 0xFFD2DEE8;
    private static final int EDGE = 0xFF8FA6BC;
    private static final int BONE = 0xFFD9DFE0;
    private static final int SKULL = 0xFFF0EEE2;
    private static final int SHADE = 0xFFA9B4BE;
    private static final int HOLLOW = 0xFF10161E;
    private static final int COLD = 0xFF9FE4F2;

    // Asked for anew after every other brush: a second one ends what the first began.
    private static final String HIDE = "bula_horse";

    /** From the middle of one to its nose, in blocks. */
    private static final double NOSE = 3.7;

    /** How long the mist stays, in ticks, and one puff of it every so many blocks. */
    private static final double TRAIL = 16;

    private static final double PUFFS = 1.6;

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
                double size = 0.95 + 0.2 * Paint.random(effect.getId(), i);
                // Its nose is where the blow is, all of it is behind.
                double at0 = run - NOSE * size;
                Vec3 foot = lane.at(Math.max(0, at0));
                Vec3 next = lane.at(Math.clamp(at0 + 1, 1, end));
                Vec3 ahead =
                        next.subtract(foot).lengthSqr() < 0.01
                                ? way
                                : next.subtract(foot).normalize().lerp(way, 0.5).normalize();
                if (at0 < 0) {
                    foot = foot.add(way.scale(at0));
                }
                double beat = age * 0.62 + 6.3 * Paint.random(effect.getId(), i + 31);
                horse(
                        paint,
                        foot,
                        ahead,
                        size,
                        beat,
                        seen * (0.25 + 0.75 * paint.clear(foot.add(0, 1.5, 0))));
            }
            trail(paint, effect, lane, i, run, end, shape.getDouble("speed"));
        }
    }

    /** Mist stays where one has run, and thins out. */
    private static void trail(
            Paint paint,
            AttackEffect effect,
            Track lane,
            int which,
            double run,
            double end,
            double speed) {
        Paint.Brush puff = paint.covering("bula_puff");
        double first = Math.ceil(Math.max(0, run - NOSE - TRAIL * speed) / PUFFS);
        for (double k = first; k * PUFFS < Math.min(end, run - NOSE); k++) {
            double since = (run - NOSE - k * PUFFS) / speed / TRAIL;
            int seed = (int) k * 8 + which;
            Vec3 at =
                    lane.at(k * PUFFS)
                            .add(
                                    Paint.random(seed, 1) - 0.5,
                                    0.5 + 0.7 * since,
                                    Paint.random(seed, 2) - 0.5);
            puff.sprite(
                    at, 0.7 + 0.8 * since, Paint.alpha(MIST, 0.4 * (1 - since) * paint.clear(at)));
        }
    }

    /**
     * A horse of the dead in its own frame, in blocks: ahead, up, right. In front it is bone and
     * hide, with light behind its broken ribs; toward its tail it is only mist.
     */
    private static void horse(
            Paint paint, Vec3 foot, Vec3 ahead, double size, double beat, double seen) {
        Vec3 right = new Vec3(-ahead.z, 0, ahead.x).normalize();
        Vec3 up = right.cross(ahead).normalize();
        up = up.y < 0 ? up.scale(-1) : up;
        // It leaps: up with its legs gathered, down onto its forelegs.
        double leap = 0.5 + 0.5 * Math.sin(beat);
        double pitch = 0.16 * Math.cos(beat);
        Vec3 nose = ahead.scale(Math.cos(pitch)).add(up.scale(Math.sin(pitch)));
        Vec3 crown = up.scale(Math.cos(pitch)).subtract(ahead.scale(Math.sin(pitch)));
        Vec3 middle = foot.add(up.scale((0.1 + 0.5 * leap) * size));
        Boxes.Frame frame =
                new Boxes.Frame(middle, nose.scale(size), crown.scale(size), right.scale(size));
        // The hind part first: it is behind the rest, and hardly there.
        puffs(paint, frame, beat, seen);
        leg(paint, frame, -1.15, 2.3, 0.24, beat + 2.5, false, seen * 0.55);
        leg(paint, frame, -1.0, 2.3, -0.24, beat + 3.1, false, seen * 0.45);
        Loft.draw(
                paint.covering(HIDE),
                frame,
                0,
                BONE,
                seen,
                new Loft.Ring(1.4, 2.3, 0.34, 0.2, 1),
                new Loft.Ring(1.0, 2.25, 0.6, 0.38, 1),
                new Loft.Ring(0.35, 2.35, 0.56, 0.4, 0.92),
                new Loft.Ring(-0.4, 2.55, 0.36, 0.3, 0.7),
                new Loft.Ring(-1.1, 2.6, 0.44, 0.34, 0.4),
                new Loft.Ring(-1.75, 2.45, 0.2, 0.16, 0));
        // The gaps in its side, lit from within.
        for (int side : new int[] {-1, 1}) {
            double out = 0.42 * side;
            paint.covering("bula_ribs")
                    .face(
                            frame.at(1.05, 2.78, 0.4 * side),
                            frame.at(-0.45, 2.88, 0.33 * side),
                            frame.at(-0.45, 2.28, 0.33 * side),
                            frame.at(1.05, 1.72, out),
                            0,
                            0,
                            1,
                            1,
                            Paint.alpha(0xFFFFFFFF, seen),
                            Paint.alpha(0xFFFFFFFF, seen));
        }
        leg(paint, frame, 0.95, 1.95, 0.24, beat, true, seen);
        leg(paint, frame, 1.1, 1.95, -0.24, beat + 0.65, true, seen);
        neck(paint, frame, beat, seen);
        for (int i = 0; i < 3; i++) {
            double wave = 0.3 * Math.sin(beat * 0.9 - i);
            paint.covering("bula_lock")
                    .band(
                            frame.at(-1.5, 2.55 - 0.1 * i, 0.1 * (i - 1)),
                            frame.at(-3.4 - 0.4 * i, 2.3 + wave - 0.3 * i, 0.35 * (i - 1)),
                            0.5,
                            0.9,
                            Paint.alpha(MIST, 0.6 * seen),
                            Paint.alpha(MIST, 0));
        }
    }

    /** Long and low, the head stretched out before it, the jaw open. */
    private static void neck(
            Paint paint, Boxes.Frame frame, double beat, double seen) {
        double nod = 0.12 * Math.sin(beat + 0.8);
        Paint.Brush hide = paint.covering(HIDE);
        Loft.draw(
                hide,
                frame,
                0,
                BONE,
                seen,
                new Loft.Ring(1.0, 2.5, 0.46, 0.25, 1),
                new Loft.Ring(1.7, 2.8, 0.3, 0.17, 1).turned(1, 2.5, nod),
                new Loft.Ring(2.35, 2.95, 0.22, 0.13, 1).turned(1, 2.5, nod));
        Loft.draw(
                hide,
                frame,
                0,
                SKULL,
                seen,
                new Loft.Ring(2.2, 2.98, 0.22, 0.17, 1).turned(1, 2.5, nod),
                new Loft.Ring(2.6, 2.93, 0.27, 0.2, 1).turned(1, 2.5, nod),
                new Loft.Ring(3.1, 2.72, 0.15, 0.11, 1).turned(1, 2.5, nod),
                new Loft.Ring(3.65, 2.5, 0.14, 0.12, 1).turned(1, 2.5, nod));
        Loft.draw(
                hide,
                frame,
                0,
                SHADE,
                seen,
                new Loft.Ring(2.4, 2.72, 0.12, 0.14, 1).turned(1, 2.5, nod),
                new Loft.Ring(2.9, 2.35, 0.07, 0.09, 1).turned(1, 2.5, nod),
                new Loft.Ring(3.4, 2.08, 0.06, 0.09, 1).turned(1, 2.5, nod));
        for (int side : new int[] {-1, 1}) {
            Loft.Ring eye = new Loft.Ring(2.68, 2.97, 0, 0, 1).turned(1, 2.5, nod);
            Boxes.box(
                    hide,
                    frame,
                    new Vec3(eye.x(), eye.y(), 0.17 * side),
                    0.3,
                    0.2,
                    0.1,
                    -0.4,
                    Paint.alpha(HOLLOW, seen));
            Loft.draw(
                    hide,
                    frame,
                    0.13 * side,
                    SHADE,
                    seen,
                    new Loft.Ring(2.35, 3.12, 0.07, 0.05, 1).turned(1, 2.5, nod),
                    new Loft.Ring(2.0, 3.32, 0.02, 0.02, 1).turned(1, 2.5, nod));
        }
        for (int side : new int[] {-1, 1}) {
            Loft.Ring eye = new Loft.Ring(2.68, 2.97, 0, 0, 1).turned(1, 2.5, nod);
            Vec3 light = frame.at(eye.x(), eye.y(), 0.24 * side);
            paint.glowing("bula_glow").sprite(light, 0.26, Paint.light(COLD, 0.9 * seen));
            // The light of its eyes stays behind a little too.
            paint.glowing("bula_glow")
                    .band(
                            light,
                            frame.at(eye.x() - 0.9, eye.y() + 0.15, 0.32 * side),
                            0.16,
                            0.02,
                            Paint.light(COLD, 0.5 * seen),
                            Paint.light(COLD, 0));
        }
        for (int i = 0; i < 6; i++) {
            double wave = 0.16 * Math.sin(beat * 1.1 - 0.8 * i);
            Loft.Ring root =
                    new Loft.Ring(2.3 - 0.24 * i, 3.12 - 0.05 * i, 0, 0, 1).turned(1, 2.5, nod);
            paint.covering("bula_lock")
                    .band(
                            frame.at(root.x(), root.y(), 0),
                            frame.at(
                                    root.x() - 1.1 - 0.12 * (i % 3),
                                    root.y() + 0.3 + wave,
                                    0.12 * (i % 3 - 1)),
                            0.3,
                            0.5,
                            Paint.alpha(MIST, 0.85 * seen),
                            Paint.alpha(MIST, 0));
        }
    }

    /** Thin, with a knee; the lower part folds on its way forward, and the hoof strikes light. */
    private static void leg(
            Paint paint,
            Boxes.Frame frame,
            double hip,
            double high,
            double out,
            double turn,
            boolean front,
            double seen) {
        double swing = 0.95 * Math.sin(turn);
        double fold = (front ? -1 : -0.75) * (0.65 + 0.65 * Math.cos(turn));
        double upper = high * 0.47;
        double lower = high * 0.45;
        double kneeX = hip + Math.sin(swing) * upper;
        double kneeY = high - Math.cos(swing) * upper;
        double low = swing + fold;
        double hoofX = kneeX + Math.sin(low) * lower;
        double hoofY = kneeY - Math.cos(low) * lower;
        Paint.Brush hide = paint.covering(HIDE);
        Loft.draw(
                hide,
                frame,
                out,
                BONE,
                seen,
                new Loft.Ring(hip, high + 0.15, 0.24, 0.13, 1),
                new Loft.Ring((hip + kneeX) / 2, (high + kneeY) / 2, 0.13, 0.09, 1),
                new Loft.Ring(kneeX, kneeY, 0.1, 0.08, 1),
                new Loft.Ring(kneeX, kneeY - 0.05, 0.08, 0.07, 1),
                new Loft.Ring(hoofX, hoofY, 0.05, 0.05, 1));
        Boxes.box(
                hide,
                frame,
                new Vec3(hoofX + 0.05, hoofY - 0.05, out),
                0.22,
                0.16,
                0.17,
                low,
                Paint.alpha(HOLLOW, seen));
        // It is down while it swings back.
        double down = Math.max(0, -Math.cos(turn));
        double spark = down * down * down;
        if (spark > 0.05) {
            Vec3 hoof = frame.at(hoofX, hoofY - 0.1, out);
            paint.glowing("bula_glow")
                    .sprite(hoof, 0.5 * spark, Paint.light(COLD, 0.8 * seen * spark));
        }
    }

    private static void puffs(Paint paint, Boxes.Frame frame, double beat, double seen) {
        Paint.Brush puff = paint.covering("bula_puff");
        for (int i = 0; i < 6; i++) {
            Vec3 at =
                    frame.at(
                            -1.1 - 0.5 * i,
                            2.2 - 0.18 * i + 0.15 * Math.sin(beat + i),
                            0.22 * Math.sin(i * 2.2));
            puff.sprite(at, 0.55 + 0.1 * i, Paint.alpha(MIST, (0.5 - 0.075 * i) * seen));
        }
    }
}
