package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.bula.BulaAttacks;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import io.github.virtuouz.slop.bosses.entity.Boss;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** What Bula binds with: the ribbons on the ground and around whom they caught, and the strings. */
final class BondPainter {
    private static final int GOLD = 0xFFE8B04E;
    private static final int DARK = 0xFF8A5418;
    private static final int STRING = 0xFFE9E2CC;
    private static final int GREEN = 0xFF6FE0B0;
    private static final int SEGMENTS = 48;
    private static final int LOOPS = 3;
    private static final int HOLDS = 1;
    private static final int EMPTY = 2;
    private static final int BLOCKED = 1;
    private static final int TAKEN = 2;
    private static final int FADES = 10;
    private static final double CLOSED = 0.55;
    private static final double EYES = 1.4;
    // Head, hands and feet, in blocks from the feet: to the right and up.
    private static final double[][] TIES = {
        {0, 1.75}, {0.4, 1}, {-0.4, 1}, {0.15, 0.2}, {-0.15, 0.2}
    };

    private BondPainter() {}

    /**
     * Shape: {@code warn} ticks, {@code radius}. Stages: 0 draws together, 1 holds someone, 2
     * caught nobody.
     */
    static void ribbons(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        int warn = effect.shape().getInt("warn");
        double radius = effect.shape().getFloat("radius");
        double since = effect.stageAge() + partialTick;
        double left = effect.stage() == EMPTY ? 1 - Paint.ease(since, 0, FADES) : 1;
        if (effect.stage() != HOLDS) {
            // The edge of the ring stays where it is: inside it one is caught.
            loop(paint, at, radius, 0.02, 0.14, age * 0.04, 0, GOLD, left * Paint.ease(age, 0, 4));
            double drawn = Paint.ease(age, 0, warn);
            // They rise at once: whoever looks up at him wouldn't see a ring on the ground.
            double risen = Paint.ease(age, 0, 6);
            for (int i = 0; i < LOOPS; i++) {
                double wide = radius * (1 - drawn * (0.35 + 0.2 * i));
                // The nearer, the higher, so that they stay just below their eyes.
                double high = risen * (EYES - 0.22 * wide) * i / (LOOPS - 1);
                loop(
                        paint,
                        at,
                        wide,
                        0.1 + high,
                        0.09,
                        age * 0.12 * (i % 2 == 0 ? 1 : -1),
                        0.04,
                        i % 2 == 0 ? GOLD : DARK,
                        left * risen * (0.6 + 0.4 * drawn));
            }
            return;
        }
        double shut = Paint.ease(since, 0, 3);
        for (int i = 0; i < LOOPS; i++) {
            double wide = radius * 0.5 + (CLOSED - radius * 0.5) * shut;
            // Low enough that whoever is held still sees what comes.
            loop(
                    paint,
                    at,
                    wide,
                    0.25 + 0.38 * i,
                    0.2,
                    age * 0.05 + i,
                    0.1,
                    i % 2 == 0 ? GOLD : DARK,
                    0.95);
        }
    }

    /** One ribbon around a place, standing on its edge and waving a little. */
    private static void loop(
            Paint paint,
            Vec3 at,
            double radius,
            double over,
            double high,
            double turn,
            double wave,
            int rgb,
            double alpha) {
        Paint.Brush brush = paint.covering("bula_plain");
        int color = Paint.alpha(rgb, alpha);
        Vec3 up = new Vec3(0, high, 0);
        for (int i = 0; i < SEGMENTS; i++) {
            Vec3 a = on(paint, at, radius, i, over, turn, wave);
            Vec3 b = on(paint, at, radius, i + 1, over, turn, wave);
            brush.face(a.add(up), b.add(up), b, a, 0, 0, 1, 1, color, color);
        }
    }

    private static Vec3 on(
            Paint paint, Vec3 at, double radius, int i, double over, double turn, double wave) {
        double angle = Math.PI * 2 * i / SEGMENTS;
        double lift = over + wave * (1 + Math.sin(angle * 4 + turn * 6));
        return paint.onGround(
                at.add(Math.cos(angle + turn) * radius, 0, Math.sin(angle + turn) * radius), lift);
    }

    /**
     * Shape: {@code prey} the number of whom he is after, {@code warn} ticks. Stages: 0 reaches
     * them, 1 something is between, 2 he has them.
     */
    static void strings(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        Boss boss = effect.boss();
        if (boss == null) {
            return;
        }
        int warn = effect.shape().getInt("warn");
        Entity prey = effect.level().getEntity(effect.shape().getInt("prey"));
        Vec3 feet = prey == null ? at : prey.getPosition(partialTick);
        Vec3 cross = BulaAttacks.cross(boss, partialTick);
        Vec3 way = feet.subtract(cross).multiply(1, 0, 1).normalize();
        Vec3 right = new Vec3(-way.z, 0, way.x);
        double drawn = Paint.ease(age, 0, warn);
        boolean slack = effect.stage() == BLOCKED;
        double left = age < warn ? 1 : 1 - Paint.ease(age, warn, warn + FADES);
        int color = effect.stage() == TAKEN || !slack && drawn > 0.6 ? GREEN : STRING;
        for (int i = 0; i < TIES.length; i++) {
            Vec3 tie = feet.add(right.scale(TIES[i][0])).add(0, TIES[i][1], 0);
            Vec3 from = cross.add(right.scale(0.9 * (i - 2)));
            // They hang loose at first and grow taut; loose again behind cover.
            double hang = slack ? 3 : 2.5 * (1 - drawn);
            thread(
                    paint,
                    from,
                    tie,
                    hang,
                    Paint.ease(age, 0, 8),
                    Paint.alpha(color, left * (slack ? 0.4 : 0.9)));
        }
    }

    private static void thread(
            Paint paint, Vec3 from, Vec3 to, double hang, double reach, int color) {
        int pieces = 10;
        Paint.Brush brush = paint.covering("bula_plain");
        Vec3 last = from;
        for (int i = 1; i <= pieces; i++) {
            double share = reach * i / pieces;
            Vec3 next = from.lerp(to, share).add(0, -hang * 4 * share * (1 - share), 0);
            brush.band(last, next, 0.07, 0.07, color, color);
            last = next;
        }
    }
}
