package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import io.github.virtuouz.slop.bosses.entity.Boss;
import net.minecraft.world.phys.Vec3;

/**
 * The staff's spiral, laid on the ground. Its rim is where the burst ends. It turns faster and
 * faster, wisps are drawn in from as far as it pulls, and threads climb in its middle until it
 * bursts outward.
 */
final class VortexPainter {
    private static final int GOLD = 0xFFECBA54;
    private static final int PALE = 0xFFFFF0BA;
    private static final int WISPS = 40;
    private static final int THREADS = 5;
    private static final int THREAD_PIECES = 14;
    private static final int RAYS = 28;

    private VortexPainter() {}

    static void paint(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        int warn = effect.shape().getInt("warn");
        int burst = effect.shape().getInt("burst");
        double radius = effect.shape().getFloat("radius");
        double reach = effect.shape().getFloat("reach");
        double share = Math.min(1, age / burst);
        if (age < burst) {
            double turn = age * 0.04 + age * age * 0.0032;
            double grown = radius * Paint.ease(age, 0, Math.min(12, warn));
            paint.covering("bula_spiral")
                    .decal(at, Math.max(grown, 1.7), turn, 0, Paint.alpha(-1, 0.55 + 0.45 * share));
            wisps(paint, paint.glowing("bula_plain"), effect, at, age, warn, reach);
            threads(
                    paint.covering("bula_plain"),
                    at,
                    age,
                    share * (0.25 + 0.75 * paint.clear(at)),
                    turn);
            thread(paint, effect, at, partialTick, share);
            paint.glowing("bula_glow")
                    .sprite(
                            at.add(0, 0.6 + share, 0),
                            0.6 + 1.2 * share * share,
                            Paint.light(GOLD, 0.35 * share * paint.clear(at)));
        } else {
            burst(paint, at, age - burst, radius);
        }
    }

    /** Short lines that run inward along the ground: how far it pulls, and which way. */
    private static void wisps(
            Paint paint,
            Paint.Brush plain,
            AttackEffect effect,
            Vec3 at,
            float age,
            int warn,
            double reach) {
        double strength = Paint.ease(age, warn - 8, warn + 4);
        if (strength <= 0) {
            return;
        }
        for (int i = 0; i < WISPS; i++) {
            float seed = Paint.random(effect.getId(), i);
            double way = (age / (16 + 10 * seed) + seed * 7) % 1;
            double angle = seed * 40 + way * way * 2.4;
            double far = reach * (1 - way);
            Vec3 head = place(paint, at, angle, far);
            Vec3 tail = place(paint, at, angle - 0.1, Math.min(reach, far + 1.6));
            double light = strength * Math.min(1, way * 5) * Math.min(1, (1 - way) * 6);
            plain.band(head, tail, 0.14, 0.02, Paint.light(PALE, light), 0xFF000000);
        }
    }

    private static Vec3 place(Paint paint, Vec3 at, double angle, double far) {
        return paint.onGround(at.add(Math.cos(angle) * far, 0, Math.sin(angle) * far), 0.25);
    }

    /** What climbs out of the middle, higher as the burst comes near. */
    private static void threads(Paint.Brush plain, Vec3 at, float age, double share, double turn) {
        double high = 6 * share * share;
        for (int i = 0; i < THREADS; i++) {
            Vec3 before = null;
            for (int piece = 0; piece <= THREAD_PIECES; piece++) {
                double up = (double) piece / THREAD_PIECES;
                double angle = -turn + i * Math.PI * 2 / THREADS + up * 5;
                double wide = (1 - up) * (1.6 - 0.7 * share) + 0.12;
                Vec3 now = at.add(Math.cos(angle) * wide, 0.1 + high * up, Math.sin(angle) * wide);
                if (before != null) {
                    int color = Paint.alpha(piece % 2 == 0 ? GOLD : PALE, (1 - up) * share);
                    plain.band(before, now, 0.16, 0.16, color, color);
                }
                before = now;
            }
        }
    }

    /** From the staff to the ground, so that it is plain whose it is. */
    private static void thread(
            Paint paint, AttackEffect effect, Vec3 at, float partialTick, double share) {
        Boss boss = effect.boss();
        if (boss == null) {
            return;
        }
        Vec3 front = Vec3.directionFromRotation(0, boss.getPreciseBodyRotation(partialTick));
        Vec3 left = new Vec3(front.z, 0, -front.x);
        Vec3 star =
                boss.getPosition(partialTick)
                        .add(
                                left.scale(3.7)
                                        .add(front.scale(3.6))
                                        .add(0, 19.5, 0)
                                        .scale(boss.getScale()));
        // It ends well over their heads: it says whose it is, and mustn't hang before their eyes.
        paint.covering("bula_plain")
                .band(
                        star,
                        star.lerp(at, 0.6),
                        0.35,
                        0.05,
                        Paint.alpha(GOLD, 0.4 + 0.5 * share),
                        Paint.alpha(GOLD, 0));
    }

    private static void burst(Paint paint, Vec3 at, float since, double radius) {
        double out = 1 - Math.pow(1 - Math.min(1, since / 7), 3);
        double left = 1 - Paint.ease(since, 5, 22);
        double light = left * (0.15 + 0.85 * paint.clear(at));
        paint.covering("bula_spiral")
                .decal(at, Math.max(1.7, radius * out), since * 0.5, 0, Paint.alpha(-1, left));
        // Gold that covers, not light that adds up: that would be a white flash by day.
        Paint.Brush streaks = paint.covering("bula_streaks");
        for (int i = 0; i < RAYS; i++) {
            float seed = Paint.random(i, 77);
            double angle = (i + seed * 0.6) * Math.PI * 2 / RAYS;
            double far = radius * out * (0.75 + 0.25 * seed);
            Vec3 way = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 foot = at.add(way.scale(far * 0.35)).add(0, 0.1, 0);
            Vec3 tip = at.add(way.scale(far)).add(0, (1.2 + 3.6 * seed) * out, 0);
            streaks.band(
                    foot,
                    tip,
                    0.9,
                    0.1,
                    Paint.alpha(GOLD, 0.8 * light),
                    Paint.alpha(PALE, 0.3 * light));
        }
        streaks.tube(
                at,
                at.add(0, 9 * out, 0),
                1.6 * left,
                0.4 * left,
                8,
                since * 0.3,
                Paint.alpha(GOLD, 0.7 * light),
                Paint.alpha(PALE, 0));
        paint.glowing("bula_glow")
                .sprite(
                        at.add(0, 1, 0),
                        radius * 0.4 * (1 + out),
                        Paint.light(GOLD, 0.25 * light * out));
    }
}
