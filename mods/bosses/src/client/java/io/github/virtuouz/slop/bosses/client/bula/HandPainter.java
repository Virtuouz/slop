package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The shadow of the Hand of Authority, darker the nearer it comes, and the dust that runs out from
 * the blow. For the sweep it is half a circle before him.
 *
 * <p>Shape: {@code warn} and {@code end} ticks, {@code radius}, {@code yaw} he faces, {@code
 * sweep}, or {@code dust} the radius the dust goes to.
 */
final class HandPainter {
    private static final int DUST = 0xFFC2B49A;
    private static final int SPOKES = 40;
    // As in the attack.
    private static final double DUST_SPEED = 0.35;
    private static final double DUST_HIGH = 0.6;

    private HandPainter() {}

    static void paint(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        int warn = effect.shape().getInt("warn");
        double radius = effect.shape().getFloat("radius");
        double turn = Math.PI - effect.shape().getFloat("yaw") * Mth.DEG_TO_RAD;
        double near = Paint.ease(age, 0, warn);
        double since = age - warn;
        double left = 1 - Paint.ease(since, 0, 8);
        if (left > 0) {
            if (effect.shape().getBoolean("sweep")) {
                paint.covering("bula_sweep")
                        .decal(at, radius, turn, 0, Paint.alpha(-1, left * (0.4 + 0.6 * near)));
            } else {
                paint.covering("bula_hand_shadow")
                        .decal(at, radius, turn, 0, Paint.alpha(-1, left * (0.3 + 0.7 * near)));
                paint.covering("bula_hand_rim")
                        .decal(
                                at,
                                radius,
                                turn,
                                0.01,
                                Paint.alpha(-1, left * Paint.ease(age, 0, 4)));
            }
        }
        double most = effect.shape().getFloat("dust");
        double far = radius + since * DUST_SPEED;
        if (since > 0 && far < most) {
            dust(paint, at, far, 1 - Paint.ease(far, most - 1.5, most));
        }
    }

    private static void dust(Paint paint, Vec3 at, double radius, double left) {
        Paint.Brush brush = paint.covering("bula_mist");
        Vec3 up = new Vec3(0, DUST_HIGH, 0);
        for (int i = 0; i < SPOKES; i++) {
            Vec3 a = on(paint, at, radius, i);
            Vec3 b = on(paint, at, radius, i + 1);
            Vec3 c = on(paint, at, radius - 0.9, i + 1);
            Vec3 d = on(paint, at, radius - 0.9, i);
            double seen = left * (0.4 + 0.6 * paint.clear(a, b));
            int thick = Paint.alpha(DUST, seen);
            brush.face(a.add(up), b.add(up), b, a, i * 0.4, 0, (i + 1) * 0.4, 0.3, thick, thick);
            brush.face(
                    a.add(up),
                    b.add(up),
                    c,
                    d,
                    i * 0.4,
                    0,
                    (i + 1) * 0.4,
                    0.5,
                    thick,
                    Paint.alpha(DUST, 0));
        }
    }

    private static Vec3 on(Paint paint, Vec3 at, double radius, int i) {
        double angle = Math.PI * 2 * i / SPOKES;
        return paint.onGround(at.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius), 0.02);
    }
}
