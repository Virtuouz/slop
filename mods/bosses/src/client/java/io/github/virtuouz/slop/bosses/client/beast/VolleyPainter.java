package io.github.virtuouz.slop.bosses.client.beast;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.beast.Arc;
import io.github.virtuouz.slop.bosses.beast.Orbs;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * The volley. Around her lies a bright gold ring: whoever is in it is safe. Outside every place
 * where an orb will burst is marked, dimly while she gathers and burning once they fly. The orbs
 * are small black suns with a tail of fire.
 */
final class VolleyPainter {
    private static final double SPLASH = 9;
    private static final int TAIL = 4;

    private VolleyPainter() {}

    static void paint(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        Land land = Land.of(effect);
        Orbs orbs = Orbs.load(effect.shape(), at);
        // Those that are aimed come with the second stage.
        List<Orbs.Orb> all = land.once(orbs.aimed().size(), () -> orbs.fly(effect.level()));
        boolean flying = effect.stage() > 0;
        double since = flying ? effect.stageAge() + partialTick : -1;
        safe(paint, land, orbs, at, age, flying ? 1 - Paint.ease(since, 20, 34) : 1);
        Paint.Brush plain = paint.covering(Land.PLAIN);
        double seen = Paint.ease(age, 6, 20);
        for (Orbs.Orb orb : all) {
            if (flying && since > orb.ticks()) {
                continue;
            }
            double share = flying ? since / orb.ticks() : 0;
            mark(plain, orb, orbs.splash(), share, seen * (flying ? 0.95 : 0.4));
        }
        if (!flying) {
            return;
        }
        Paint.Brush fire = paint.glowing(Land.PLAIN);
        for (Orbs.Orb orb : all) {
            if (since < orb.ticks()) {
                Vec3 head = orb.at(since / orb.ticks());
                double near = paint.clear(head);
                for (int i = 0; i < TAIL; i++) {
                    Vec3 from = orb.at((since - i * 0.8) / orb.ticks());
                    Vec3 to = orb.at((since - (i + 1) * 0.8) / orb.ticks());
                    if (from.distanceToSqr(to) > 1.0E-4) {
                        fire.band(
                                from,
                                to,
                                0.42 * (1 - (double) i / TAIL),
                                0.42 * (1 - (i + 1.0) / TAIL),
                                Paint.light(Land.ORANGE, near * (1 - (double) i / TAIL)),
                                Paint.light(Land.SUN, near * (1 - (i + 1.0) / TAIL)));
                    }
                }
            }
        }
        Paint.Brush ball = paint.solid("ember_ball");
        for (Orbs.Orb orb : all) {
            if (since < orb.ticks()) {
                ball.sprite(orb.at(since / orb.ticks()), orb.aimed() ? 0.55 : 0.4, 0xFFFFFFFF);
            }
        }
        Paint.Brush flame = paint.covering("beast_flame");
        for (Orbs.Orb orb : all) {
            double burst = since - orb.ticks();
            if (burst >= 0 && burst < SPLASH) {
                splash(paint, flame, orb, orbs.splash(), burst / SPLASH);
            }
        }
    }

    private static void safe(Paint paint, Land land, Orbs orbs, Vec3 at, float age, double left) {
        if (left <= 0) {
            return;
        }
        double open = Paint.ease(age, 0, 8);
        Arc eye = new Arc(at, 0, orbs.eye() * open, 180, 0);
        Paint.Brush plain = paint.covering(Land.PLAIN);
        land.fill(plain, eye, 0, eye.radius(), 0.01, Paint.alpha(Land.GOLD, 0.22 * left));
        land.edge(plain, eye, 0.28 * open, 0.03, Paint.alpha(Land.WHITE, left));
        // Rays that run inward: come here.
        for (int i = 0; i < 16; i++) {
            double run = (age * 0.03 + i % 2 * 0.5) % 1;
            double far = orbs.eye() + 1.7 * (1 - run);
            Arc ray = new Arc(at, i * 22.5F, far + 0.5, 1.6, 0);
            land.fill(
                    plain,
                    ray,
                    far,
                    far + 0.5,
                    0.04,
                    Paint.alpha(Land.GOLD, 0.9 * left * open * Math.sin(Math.PI * run)));
        }
        // It stands up a little, so that it is found from afar and over uneven ground.
        Paint.Brush glow = paint.glowing(Land.PLAIN);
        int steps = 32;
        for (int i = 0; i < steps; i++) {
            Vec3 a = land.on(eye.point(360.0 * i / steps, eye.radius()), 0);
            Vec3 b = land.on(eye.point(360.0 * (i + 1) / steps, eye.radius()), 0);
            double strong = 0.45 * left * open * paint.clear(a);
            glow.face(
                    a,
                    b,
                    b.add(0, 1.1, 0),
                    a.add(0, 1.1, 0),
                    0,
                    0,
                    1,
                    1,
                    Paint.light(Land.GOLD, strong),
                    Paint.light(Land.GOLD, 0));
        }
    }

    /** Flat, as one splash is hardly wider than a step of the land. */
    private static void mark(
            Paint.Brush brush, Orbs.Orb orb, double radius, double share, double seen) {
        int steps = 14;
        for (int i = 0; i < steps; i++) {
            Vec3 a = around(i, steps);
            Vec3 b = around(i + 1, steps);
            double lift = 0.03;
            Vec3 middle = orb.to().add(0, lift - 0.05, 0);
            face(brush, middle, a, b, 0, radius * share, Paint.alpha(Land.SUN, 0.6 * seen));
            face(brush, middle, a, b, radius - 0.1, radius, Paint.alpha(Land.ORANGE, seen));
        }
    }

    private static Vec3 around(int i, int steps) {
        double angle = Math.PI * 2 * i / steps;
        return new Vec3(Math.cos(angle), 0, Math.sin(angle));
    }

    private static void face(
            Paint.Brush brush, Vec3 middle, Vec3 a, Vec3 b, double from, double to, int color) {
        if (to <= from) {
            return;
        }
        brush.face(
                middle.add(a.scale(from)),
                middle.add(b.scale(from)),
                middle.add(b.scale(to)),
                middle.add(a.scale(to)),
                0,
                0,
                1,
                1,
                color,
                color);
    }

    private static void splash(
            Paint paint, Paint.Brush flame, Orbs.Orb orb, double radius, double share) {
        double out = radius * Paint.ease(share, -0.6, 0.6);
        double high = 1.5 * Math.sin(Math.PI * Math.min(1, share * 0.85 + 0.2));
        for (int i = 0; i < 6; i++) {
            Vec3 way = around(i, 6);
            Vec3 foot = orb.to().add(way.scale(out * 0.8));
            double seen = (1 - share) * Math.max(0.3, paint.clear(foot));
            PoolPainter.upright(
                    paint,
                    flame,
                    foot,
                    foot.add(way.scale(0.3)).add(0, high, 0),
                    0.35,
                    Paint.alpha(0xFFFFFFFF, seen));
        }
    }
}
