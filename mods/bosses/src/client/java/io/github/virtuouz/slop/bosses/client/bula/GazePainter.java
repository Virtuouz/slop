package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bula;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * His look. It isn't a beam of light but an iris drawn out to the ground: threads, with rings that
 * run down along them, and in their middle the dark slit of the pupil. While it warns only the
 * pupil reaches down, and on the ground the rim of the iris closes in. When it is closed, it hurts.
 * The pupil on the ground turns to whoever is nearest.
 */
final class GazePainter {
    private static final int GREEN = 0xFF96E282;
    private static final int EDGE = 0xFF4CB56A;
    private static final int DARK = 0xFF06170F;
    private static final double AT_EYE = 0.35;
    // How far the rim is still open when it first shows, in widths of the ray.
    private static final double OPEN = 3.6;
    private static final double RINGS_APART = 3.4;
    private static final double RING_LONG = 0.5;
    private static final int SIDES = 12;
    private static final double SEES = 24;

    private GazePainter() {}

    static void paint(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        Boss boss = effect.boss();
        if (boss == null) {
            return;
        }
        int warn = effect.shape().getInt("warn");
        int end = effect.shape().getInt("end");
        double radius = effect.shape().getFloat("radius");
        double open = Paint.ease(age, warn - 4, warn + 3) * (1 - Paint.ease(age, end, end + 9));
        double there = Paint.ease(age, 0, 5) * (1 - Paint.ease(age, end, end + 12));
        Vec3 eye = Bula.eye(boss, partialTick);
        // It reaches down in the first moments.
        Vec3 to = eye.lerp(at, Paint.ease(age, 0, 6));
        // Its colors cover, so that they hold against a bright sky, and whoever stands in it sees
        // through it.
        double clear = 0.12 + 0.88 * paint.clear(eye, to);

        double closed = Paint.ease(age, 2, warn);
        double rim = radius * (OPEN + (1.25 - OPEN) * closed);
        paint.covering("bula_look_rim").decal(at, rim, -age * 0.015, 0.01, Paint.alpha(-1, there));
        paint.covering("bula_look")
                .decal(
                        at,
                        radius * (2.1 - 0.5 * closed),
                        age * 0.01,
                        0,
                        Paint.alpha(-1, there * (0.35 + 0.65 * closed)));
        pupil(paint, effect, at, radius, open, there, partialTick);

        if (open > 0.01) {
            paint.covering("bula_threads")
                    .tube(
                            eye,
                            to,
                            AT_EYE * open,
                            radius * open,
                            SIDES,
                            age * 0.05,
                            Paint.alpha(-1, 0.95 * open * clear),
                            Paint.alpha(-1, 0.85 * open * clear));
            rings(paint, eye, to, age, radius, open * clear);
        }
        slit(paint, eye, to, 0.09 + 0.3 * open, there * clear);
        paint.glowing("bula_glow")
                .sprite(eye, 1.1 + 0.9 * open, Paint.light(GREEN, 0.45 * there));
    }

    /** The pupil in the air, with a thin bright edge. It is all there is of the look at first. */
    private static void slit(Paint paint, Vec3 eye, Vec3 to, double wide, double seen) {
        paint.covering("bula_plain")
                .band(
                        eye,
                        to,
                        wide * 0.7 + 0.1,
                        wide + 0.12,
                        Paint.alpha(EDGE, seen),
                        Paint.alpha(GREEN, seen));
        // A little nearer, so that the dark is always before its edge.
        Vec3 nearer = paint.camera().subtract(eye.lerp(to, 0.5)).normalize().scale(0.05);
        int dark = Paint.alpha(DARK, seen);
        paint.covering("bula_plain")
                .band(eye.add(nearer), to.add(nearer), wide * 0.7, wide, dark, dark);
    }

    /** They run down to the ground and grow with it. */
    private static void rings(
            Paint paint, Vec3 eye, Vec3 to, float age, double radius, double strength) {
        double length = to.distanceTo(eye);
        Vec3 way = to.subtract(eye).normalize();
        Vec3 side =
                Math.abs(way.y) > 0.99
                        ? new Vec3(1, 0, 0)
                        : way.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 other = side.cross(way);
        Paint.Brush brush = paint.covering("bula_iris_ring");
        for (double s = age * 0.42 % RINGS_APART; s < length; s += RINGS_APART) {
            double share = s / length;
            double wide = (AT_EYE + (radius - AT_EYE) * share) * 1.06;
            Vec3 middle = eye.add(way.scale(s));
            Vec3 back = way.scale(-RING_LONG * (0.5 + share));
            int color =
                    Paint.alpha(
                            -1, strength * Math.min(1, share * 6) * Math.min(1, (length - s) / 2));
            for (int i = 0; i < SIDES; i++) {
                Vec3 one = middle.add(around(side, other, i).scale(wide));
                Vec3 two = middle.add(around(side, other, i + 1).scale(wide));
                brush.face(
                        one,
                        two,
                        two.add(back),
                        one.add(back),
                        (double) i / SIDES,
                        0,
                        (double) (i + 1) / SIDES,
                        1,
                        color,
                        color);
            }
        }
    }

    private static Vec3 around(Vec3 side, Vec3 other, int i) {
        double angle = Math.PI * 2 * i / SIDES;
        return side.scale(Math.cos(angle)).add(other.scale(Math.sin(angle)));
    }

    /** On the ground it looks at them, and widens when it has them. */
    private static void pupil(
            Paint paint,
            AttackEffect effect,
            Vec3 at,
            double radius,
            double open,
            double there,
            float partialTick) {
        Player prey = effect.level().getNearestPlayer(at.x, at.y, at.z, SEES, false);
        Vec3 way =
                prey == null
                        ? Vec3.ZERO
                        : prey.getPosition(partialTick).subtract(at).multiply(1, 0, 1);
        double far = way.length();
        Vec3 shift = far < 0.01 ? Vec3.ZERO : way.scale(Math.min(0.45 * radius, far) / far);
        double turn = far < 0.3 ? 0 : Math.atan2(way.z, way.x) - Math.PI / 2;
        double caught = open * (1 - Paint.ease(far, radius, radius * 2.5));
        paint.covering("bula_pupil")
                .decal(
                        at.add(shift),
                        radius * (0.62 + 0.3 * caught),
                        -turn,
                        0.02,
                        Paint.alpha(-1, there));
    }
}
