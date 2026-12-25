package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.bula.Spell;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bula;
import net.minecraft.world.phys.Vec3;

/**
 * The ray of his eye. While it warns it is a thread. Then it opens, as wide at its end as what it
 * holds, with the iris on the ground around it.
 */
final class GazePainter {
    private static final int GREEN = 0xFF96E282;
    private static final int PALE = 0xFFE6FFCE;

    private GazePainter() {}

    static void paint(Paint paint, Spell spell, Vec3 at, float age, float partialTick) {
        Boss boss = spell.boss();
        if (boss == null) {
            return;
        }
        int warn = spell.shape().getInt("warn");
        int end = spell.shape().getInt("end");
        double radius = spell.shape().getFloat("radius");
        double open = Paint.ease(age, warn - 4, warn + 3) * (1 - Paint.ease(age, end, end + 9));
        double there = Paint.ease(age, 0, 5) * (1 - Paint.ease(age, end, end + 12));
        Vec3 eye = Bula.eye(boss, partialTick);
        // The thread reaches down in the first moments.
        Vec3 to = eye.lerp(at, Paint.ease(age, 0, 6));
        double flicker = 0.92 + 0.08 * Math.sin(age * 1.9);

        // How long it still waits shows in the iris, which grows to its full size.
        double grown = radius * 1.45 * (0.45 + 0.55 * Paint.ease(age, 0, warn));
        paint.covering("iris")
                .decal(at, Math.max(grown, 0.7), age * 0.02, 0, Paint.alpha(-1, there * 0.9));

        Paint.Brush streaks = paint.glowing("streaks");
        if (open > 0.01) {
            streaks.tube(
                    eye,
                    to,
                    0.35 * open,
                    radius * open,
                    10,
                    age * 0.35,
                    Paint.light(GREEN, 0.5 * open),
                    Paint.light(GREEN, 0.34 * open * flicker));
            streaks.tube(
                    eye,
                    to,
                    0.2 * open,
                    radius * 0.45 * open,
                    8,
                    age * 0.6,
                    Paint.light(PALE, 0.7 * open),
                    Paint.light(GREEN, 0.6 * open));
        }
        double thread = 0.05 + 0.12 * open;
        paint.glowing("plain")
                .tube(
                        eye,
                        to,
                        thread,
                        thread,
                        5,
                        0,
                        Paint.light(PALE, there),
                        Paint.light(PALE, there * 0.8));
        Paint.Brush glow = paint.glowing("glow");
        glow.sprite(eye, 1.2 + 1.8 * open, Paint.light(GREEN, 0.8 * there * flicker));
        glow.sprite(eye, 0.5 + 0.7 * open, Paint.light(PALE, there));
        glow.sprite(at.add(0, 0.4, 0), radius * (0.6 + 1.6 * open), Paint.light(GREEN, 0.6 * open));
    }
}
