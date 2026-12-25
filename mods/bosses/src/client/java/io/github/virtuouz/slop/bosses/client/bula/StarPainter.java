package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import net.minecraft.world.phys.Vec3;

/**
 * A star of the Falling Firmament: a mark on the ground that fills until it is there, its fall, and
 * the fallen one, dark crystal that stands slanted in the ground.
 *
 * <p>Shape of the mark: {@code warn} ticks, {@code radius}. Of the fallen one: {@code stays} ticks.
 */
final class StarPainter {
    private static final int GOLD = 0xFFF2BC58;
    private static final int DUST = 0xFF9FA8C4;
    private static final double FROM = 34;
    private static final int FALLS = 13;
    private static final int SETTLES = 12;
    private static final Vec3 SLANT = new Vec3(0.28, 1, 0.16).normalize();
    private static final int CLODS = 9;
    private static final int SHARDS = 10;

    private StarPainter() {}

    static void paint(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        int warn = effect.shape().getInt("warn");
        double radius = effect.shape().getFloat("radius");
        double left = 1 - Paint.ease(age, warn, warn + SETTLES);
        paint.covering("bula_star_fill")
                .decal(
                        at,
                        Math.max(0.2, radius * Math.min(1, age / warn)),
                        0,
                        0,
                        Paint.alpha(-1, 0.9 * left));
        paint.covering("bula_star_rim")
                .decal(at, radius, 0, 0.01, Paint.alpha(-1, left * Paint.ease(age, 0, 3)));
        double down = (age - (warn - FALLS)) / FALLS;
        if (down > 0 && down < 1) {
            Vec3 star = at.add(SLANT.scale(FROM * (1 - down)));
            double seen = 0.2 + 0.8 * paint.clear(star);
            paint.covering("bula_plain")
                    .band(
                            star,
                            star.add(SLANT.scale(7)),
                            1.1,
                            0.1,
                            Paint.alpha(GOLD, 0.6 * seen),
                            Paint.alpha(GOLD, 0));
            crystal(paint, star, 1, seen);
        }
        double since = age - warn;
        if (since > 0) {
            for (int i = 0; i < CLODS; i++) {
                double turn = i * Math.PI * 2 / CLODS + effect.getId();
                double out = 0.6 + since * (0.12 + 0.1 * Paint.random(effect.getId(), i));
                Vec3 clod =
                        at.add(
                                Math.cos(turn) * out,
                                0.25 + 0.26 * since - 0.026 * since * since,
                                Math.sin(turn) * out);
                Boxes.box(
                        paint.covering("bula_plain"),
                        Boxes.upright(clod, SLANT),
                        Vec3.ZERO,
                        0.22,
                        0.22,
                        0.22,
                        since * 0.4 + i,
                        Paint.alpha(DUST, 0.8 * left));
            }
        }
    }

    static void fallen(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        int stays = effect.shape().getInt("stays");
        if (effect.stage() > 0) {
            shards(paint, effect, at, effect.stageAge() + partialTick);
            return;
        }
        double left = 1 - Paint.ease(age, stays - 14, stays);
        // Whole at a sword's reach, and gone for whoever is inside it.
        double seen = left * Math.min(1, 6 * paint.clear(at.add(0, 1.4, 0)));
        // It sinks a little as it settles, and goes under at last.
        crystal(paint, at.add(0, -0.15 * Paint.ease(age, 0, 6) - 2.2 * (1 - left), 0), 1, seen);
    }

    /** Broken: its pieces fall outward and are gone. */
    private static void shards(Paint paint, AttackEffect effect, Vec3 at, float since) {
        Paint.Brush brush = paint.covering("bula_star");
        int color = Paint.alpha(-1, 1 - Paint.ease(since, 6, 14));
        for (int i = 0; i < SHARDS; i++) {
            double turn = i * 2.4 + effect.getId();
            double out = 0.3 + since * (0.05 + 0.09 * Paint.random(effect.getId(), i));
            double up = 0.3 + 2.4 * i / SHARDS + 0.12 * since - 0.022 * since * since;
            double size = 0.3 + 0.35 * Paint.random(effect.getId(), i + SHARDS);
            Vec3 piece = at.add(Math.cos(turn) * out, Math.max(0.1, up), Math.sin(turn) * out);
            Boxes.box(
                    brush,
                    Boxes.upright(piece, SLANT),
                    Vec3.ZERO,
                    size,
                    size * 1.7,
                    size,
                    since * 0.25 + i,
                    color);
        }
    }

    /** A long slanted crystal with smaller ones at its foot. */
    private static void crystal(Paint paint, Vec3 foot, double size, double seen) {
        Paint.Brush brush = paint.covering("bula_star");
        int color = Paint.alpha(-1, seen);
        Boxes.Frame frame = Boxes.upright(foot, SLANT);
        Boxes.box(
                brush,
                frame,
                new Vec3(0.2, 1.35, 0).scale(size),
                0.95 * size,
                2.9 * size,
                0.95 * size,
                -0.3,
                color);
        Boxes.box(
                brush,
                frame,
                new Vec3(0.62, 2.95, 0).scale(size),
                0.55 * size,
                0.7 * size,
                0.55 * size,
                -0.3,
                color);
        Boxes.box(
                brush,
                frame,
                new Vec3(-0.6, 0.7, 0.3).scale(size),
                0.55 * size,
                1.7 * size,
                0.55 * size,
                0.5,
                color);
        Boxes.box(
                brush,
                frame,
                new Vec3(0.75, 0.5, -0.45).scale(size),
                0.5 * size,
                1.3 * size,
                0.5 * size,
                -0.75,
                color);
        Boxes.box(
                brush,
                frame,
                new Vec3(-0.1, 0.45, -0.7).scale(size),
                0.45 * size,
                1.1 * size,
                0.45 * size,
                0.15,
                color);
    }
}
