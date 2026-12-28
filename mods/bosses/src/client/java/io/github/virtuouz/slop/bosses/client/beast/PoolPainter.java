package io.github.virtuouz.slop.bosses.client.beast;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.beast.Arc;
import io.github.virtuouz.slop.bosses.beast.PoolStage;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The pool she is under. While it hunts, a burning thread runs to whoever it wants, with a ring at
 * their feet and a small eclipse over their head, for them and all others to see. When it lies
 * still, black fire shoots up from it, higher than any player: all around for the blow straight up,
 * and only on the side that she will swipe over.
 */
final class PoolPainter {
    private static final int FLAMES = 14;
    private static final double LOW = 0.7;
    private static final double TALL = 4.6;
    private static final double THREAD = 0.7;

    private PoolPainter() {}

    static void paint(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        CompoundTag shape = effect.shape();
        Land land = Land.of(effect);
        int stage = effect.stage();
        double since = effect.stageAge() + partialTick;
        double open = Paint.ease(age, 0, PoolStage.OPENS);
        if (stage == PoolStage.CLOSES) {
            open *= 1 - Paint.ease(since, 0, PoolStage.CLOSE_TICKS);
        }
        double radius = shape.getDouble("pool") * open;
        if (radius < 0.05) {
            return;
        }
        Entity prey = effect.level().getEntity(shape.getInt("prey"));
        if (stage == PoolStage.HUNTS && prey != null) {
            hunt(paint, land, at, radius, prey.getPosition(partialTick), prey.getBbHeight(), age);
        }
        int warn = shape.getInt("warn");
        boolean strikes = stage == PoolStage.UPPERCUT || stage == PoolStage.SWIPE;
        Arc arc = strikes ? Arc.load(shape, at) : null;
        if (strikes && since < warn) {
            SlashPainter.warning(paint, land, arc, since / warn);
        }
        land.disc(paint.covering("beast_pool"), at, radius, age * 0.05, 0.05, 0xFFFFFFFF);
        double rise =
                strikes
                        ? Paint.ease(since, 0, 7) * (1 - Paint.ease(since, warn + 3, warn + 12))
                        : 0;
        flames(paint, land, at, radius, age, stage == PoolStage.SWIPE ? arc : null, rise * open);
        if (stage == PoolStage.UPPERCUT && since >= warn) {
            column(paint, land, arc, since - warn);
        }
    }

    /**
     * @param arc only those on this side of it grow, or null for all
     */
    private static void flames(
            Paint paint, Land land, Vec3 at, double radius, float age, Arc arc, double rise) {
        Paint.Brush flame = paint.covering("beast_flame");
        for (int i = 0; i < FLAMES; i++) {
            double angle = Math.PI * 2 * i / FLAMES;
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            boolean grows = arc == null || out.dot(arc.front()) > 0.35;
            double flicker = 0.75 + 0.35 * Math.sin(age * 0.55 + i * 2.4);
            double high = (LOW + (grows ? rise * (TALL - LOW) : 0)) * flicker * Math.min(1, radius);
            Vec3 foot = land.on(at.add(out.scale(radius * 0.88)), 0);
            // Whoever stands in it still has to see her.
            double seen = Math.max(0.35, paint.clear(foot, foot.add(0, high, 0)));
            upright(
                    paint,
                    flame,
                    foot,
                    foot.add(out.scale(high * 0.12)).add(0, high, 0),
                    0.35 + 0.25 * rise,
                    Paint.alpha(0xFFFFFFFF, seen));
        }
    }

    /** A picture that stands on the ground, turned to the viewer. */
    static void upright(
            Paint paint, Paint.Brush brush, Vec3 foot, Vec3 top, double half, int color) {
        Vec3 across =
                top.subtract(foot).cross(paint.camera().subtract(foot)).normalize().scale(half);
        brush.face(
                foot.subtract(across),
                foot.add(across),
                top.add(across),
                top.subtract(across),
                0,
                1,
                1,
                0,
                color,
                color);
    }

    /** The blow itself: a ring of fire that leaps up over all of the marked circle. */
    private static void column(Paint paint, Land land, Arc arc, double since) {
        double left = 1 - Paint.ease(since, 3, 13);
        if (left <= 0) {
            return;
        }
        Paint.Brush flame = paint.covering("beast_flame");
        double high = 5.5 * Paint.ease(since, -1.5, 3);
        int count = 18;
        for (int i = 0; i < count; i++) {
            Vec3 foot = land.on(arc.point(360.0 * i / count, arc.radius() * 0.94), 0);
            double seen = left * Math.max(0.35, paint.clear(foot, foot.add(0, high, 0)));
            double own = high * (0.75 + 0.25 * Paint.random(i, 3));
            upright(paint, flame, foot, foot.add(0, own, 0), 0.55, Paint.alpha(0xFFFFFFFF, seen));
        }
    }

    private static void hunt(
            Paint paint, Land land, Vec3 at, double radius, Vec3 prey, double tall, float age) {
        double beat = 0.75 + 0.25 * Math.sin(age * 0.6);
        Paint.Brush plain = paint.covering(Land.PLAIN);
        Vec3 way = prey.subtract(at).multiply(1, 0, 1);
        double far = way.length();
        Vec3 along = way.normalize();
        Vec3 across = new Vec3(-along.z, 0, along.x);
        // The thread winds, and dashes of it run to the prey.
        for (double s = radius; s < far - THREAD; s += THREAD) {
            double run = ((s - age * 0.35) % 2.8 + 2.8) % 2.8;
            int color = Paint.alpha(run < 1.4 ? Land.ORANGE : Land.DEEP, 0.95);
            Vec3 from = thread(at, prey, along, across, s, far);
            Vec3 to = thread(at, prey, along, across, s + THREAD, far);
            Vec3 half = across.scale(run < 1.4 ? 0.12 : 0.07);
            plain.face(
                    land.on(from.subtract(half), 0.03),
                    land.on(from.add(half), 0.03),
                    land.on(to.add(half), 0.03),
                    land.on(to.subtract(half), 0.03),
                    0,
                    0,
                    1,
                    1,
                    color,
                    color);
        }
        Arc feet = new Arc(prey, 0, 0.95, 180, 0);
        land.edge(plain, feet, 0.16, 0.04, Paint.alpha(Land.SUN, beat));
        paint.solid("ember_ball")
                .sprite(prey.add(0, tall + 0.85, 0), 0.32 + 0.06 * beat, 0xFFFFFFFF);
    }

    private static Vec3 thread(Vec3 at, Vec3 prey, Vec3 along, Vec3 across, double s, double far) {
        double wide = 0.3 * Math.sin(Math.PI * Math.min(1, s / far));
        Vec3 flat = at.add(along.scale(s)).add(across.scale(Math.sin(s * 1.3) * wide));
        return new Vec3(flat.x, at.y + (prey.y - at.y) * Math.min(1, s / far), flat.z);
    }
}
