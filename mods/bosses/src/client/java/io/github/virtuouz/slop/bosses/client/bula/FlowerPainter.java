package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import net.minecraft.world.phys.Vec3;

/**
 * One flower of the Garden of Ruin. It comes up as a bud and opens flat, and a circle on the ground
 * shows how close it feels someone. Then it snaps shut, and withers.
 *
 * <p>Shape: {@code open} ticks until it is open, {@code close} ticks it takes to close, {@code
 * notices}. The stages are the attack's: 0 grows and waits, 1 closes, 2 withers.
 */
final class FlowerPainter {
    private static final int CLOSES = 1;
    private static final int WITHERS = 2;
    private static final int WITHER = 14;
    private static final int PETALS = 6;
    private static final double STEM = 0.5;
    private static final double LONG = 0.95;
    // Of the petals, from straight up, when it is a bud and when it is open.
    private static final double SHUT = 0.12;
    private static final double WIDE = 1.35;

    private FlowerPainter() {}

    static void paint(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        int open = effect.shape().getInt("open");
        double notices = effect.shape().getFloat("notices");
        double since = effect.stageAge() + partialTick;
        double grown = Paint.ease(age, 0, open * 0.6);
        double bloom = Paint.ease(age, open * 0.55, open);
        double left = 1;
        double sway = 0.06 * Math.sin(age * 0.12 + effect.getId());
        if (effect.stage() == CLOSES) {
            // It opens a little wider first, then bites all at once.
            double share = since / Math.max(1, effect.shape().getInt("close"));
            bloom = 1 + 0.25 * Paint.ease(share, 0, 0.55) - 1.25 * Paint.ease(share, 0.75, 1);
            sway = 0.08 * Math.sin(age * 3);
        } else if (effect.stage() == WITHERS) {
            left = 1 - Paint.ease(since, 4, WITHER);
            grown *= 1 - 0.7 * Paint.ease(since, 0, WITHER);
            bloom = 0.4 * Paint.ease(since, 0, WITHER);
        }
        double seen = left * (0.3 + 0.7 * paint.clear(at.add(0, 0.6, 0)));
        if (effect.stage() != WITHERS) {
            paint.covering("bula_flower_reach")
                    .decal(
                            at,
                            notices,
                            effect.getId(),
                            0,
                            Paint.alpha(-1, 0.25 + 0.75 * Paint.ease(age, 0, open)));
        }
        Vec3 foot = paint.onGround(at, 0);
        double high = STEM * grown;
        Boxes.Frame stem = Boxes.upright(foot, new Vec3(1, 0, 0));
        Boxes.box(
                paint.covering("bula_leaf"),
                stem,
                new Vec3(sway / 2, high / 2, 0),
                0.12,
                high,
                0.12,
                -sway,
                Paint.alpha(-1, seen));
        Vec3 head = foot.add(sway, high, 0);
        double size = LONG * (0.25 + 0.75 * grown);
        Paint.Brush petals = paint.covering("bula_petal");
        for (int ring = 0; ring < 2; ring++) {
            double lean = SHUT + (WIDE - 0.45 * ring - SHUT) * bloom;
            for (int i = 0; i < PETALS; i++) {
                double turn = (i + ring * 0.5) * Math.PI * 2 / PETALS + effect.getId();
                petal(
                        petals,
                        head,
                        turn,
                        lean,
                        size * (1 - 0.25 * ring),
                        Paint.alpha(ring == 0 ? 0xFFD8C8C8 : -1, seen));
            }
        }
    }

    private static void petal(
            Paint.Brush brush, Vec3 foot, double turn, double lean, double size, int color) {
        Vec3 out = new Vec3(Math.cos(turn), 0, Math.sin(turn));
        Vec3 side = new Vec3(-out.z, 0, out.x).scale(size * 0.36);
        Vec3 tip = foot.add(out.scale(Math.sin(lean) * size)).add(0, Math.cos(lean) * size, 0);
        brush.face(
                tip.subtract(side),
                tip.add(side),
                foot.add(side),
                foot.subtract(side),
                0,
                0,
                1,
                1,
                color,
                color);
    }
}
