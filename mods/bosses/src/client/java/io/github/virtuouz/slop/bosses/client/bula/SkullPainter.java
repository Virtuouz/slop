package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * One skull of the Procession of the Dead. It looks at its prey. Before it dives it shakes, its jaw
 * drops and its sockets light up; broken, it falls apart.
 *
 * <p>Shape: {@code prey} the number of whom it follows. The stages are the attack's: 0 follows, 1
 * glows, 2 dives, 3 broken.
 */
final class SkullPainter {
    private static final int EMBER = 0xFFF0A04A;
    private static final int TRAIL = 0xFFB9A98A;
    private static final int GLOWS = 1;
    private static final int DIVES = 2;
    private static final int BROKEN = 3;
    private static final int BREAKS = 10;
    private static final int PIECES = 7;
    private static final double MIDDLE = 0.4;

    private SkullPainter() {}

    static void paint(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        Vec3 middle = at.add(0, MIDDLE, 0);
        double seen = 0.15 + 0.85 * paint.clear(middle);
        double since = effect.stageAge() + partialTick;
        if (effect.stage() == BROKEN) {
            pieces(paint, effect, middle, since, seen);
            return;
        }
        Vec3 moved = at.subtract(effect.xo, effect.yo, effect.zo);
        Entity prey = effect.level().getEntity(effect.shape().getInt("prey"));
        Vec3 to = prey == null ? moved : prey.getEyePosition(partialTick).subtract(middle);
        if (to.lengthSqr() < 0.01) {
            to = new Vec3(0, 0, 1);
        }
        boolean glows = effect.stage() == GLOWS;
        boolean dives = effect.stage() == DIVES;
        double rage = glows ? Paint.ease(since, 0, 6) : dives ? 1 : 0;
        double shake = glows ? 0.05 * Math.sin(age * 4.1) : 0;
        double bob = glows || dives ? 0 : 0.08 * Math.sin(age * 0.3 + effect.getId());
        Boxes.Frame frame = Boxes.along(middle.add(0, bob, 0), to);
        int bone = Paint.alpha(-1, seen);
        Boxes.box(
                paint.covering("bula_bone"),
                frame,
                new Vec3(-0.06, 0.08, shake),
                0.62,
                0.56,
                0.62,
                0,
                bone);
        double jaw = 0.12 + 0.5 * rage;
        Boxes.box(
                paint.covering("bula_bone"),
                frame,
                new Vec3(0.05, -0.27 - 0.1 * rage, shake),
                0.46,
                0.13,
                0.46,
                -jaw,
                bone);
        // The face, just before the box.
        Vec3 a = frame.at(0.262, 0.37, shake - 0.31);
        Vec3 b = frame.at(0.262, 0.37, shake + 0.31);
        Vec3 c = frame.at(0.262, -0.21, shake + 0.31);
        Vec3 d = frame.at(0.262, -0.21, shake - 0.31);
        paint.covering("bula_skull").face(a, b, c, d, 0, 0, 1, 1, bone, bone);
        for (int side : new int[] {-1, 1}) {
            paint.glowing("bula_glow")
                    .sprite(
                            frame.at(0.3, 0.1, shake + side * 0.14),
                            0.1 + 0.2 * rage,
                            Paint.light(EMBER, (0.35 + 0.45 * rage) * seen));
        }
        if (dives) {
            paint.covering("bula_plain")
                    .band(
                            middle,
                            middle.subtract(moved.scale(3)),
                            0.5,
                            0.05,
                            Paint.alpha(TRAIL, 0.5 * seen),
                            Paint.alpha(TRAIL, 0));
        }
    }

    private static void pieces(
            Paint paint, AttackEffect effect, Vec3 middle, double since, double seen) {
        double left = 1 - Paint.ease(since, BREAKS * 0.4, BREAKS);
        for (int i = 0; i < PIECES; i++) {
            double turn = Math.PI * 2 * i / PIECES + Paint.random(effect.getId(), i);
            double out = since * (0.05 + 0.08 * Paint.random(effect.getId(), i + 50));
            Vec3 at =
                    middle.add(
                            Math.cos(turn) * out,
                            0.1 * since - 0.022 * since * since,
                            Math.sin(turn) * out);
            Vec3 way = new Vec3(Math.cos(turn), 0, Math.sin(turn));
            Boxes.box(
                    paint.covering("bula_bone"),
                    Boxes.upright(at, way),
                    Vec3.ZERO,
                    0.24,
                    0.2,
                    0.16,
                    since * 0.5 + i,
                    Paint.alpha(-1, left * seen));
        }
    }
}
