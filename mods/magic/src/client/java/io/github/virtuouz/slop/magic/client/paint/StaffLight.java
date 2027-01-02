package io.github.virtuouz.slop.magic.client.paint;

import static io.github.virtuouz.slop.core.client.fx.Motion.*;
import static io.github.virtuouz.slop.magic.impl.cast.Ember.*;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.core.client.look.Radial;
import io.github.virtuouz.slop.magic.client.SpellPainters.Frame;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class StaffLight {
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private StaffLight() {}

    private static Vec3 hand(Frame f, LivingEntity user) {
        int side = -1;
        if (!f.camera().isDetached() && f.camera().getEntity() == user) {
            // The hand is rendered separately with a fixed 70 degree field of view.
            double height =
                    1 / (Math.tan(Math.toRadians(35)) * RenderSystem.getProjectionMatrix().m11());
            return f.camera()
                    .getPosition()
                    .add(new Vec3(f.camera().getLookVector()).scale(.8))
                    .add(new Vec3(f.camera().getLeftVector()).scale(.41 * side * height))
                    .add(new Vec3(f.camera().getUpVector()).scale(-.205 * height));
        }
        // Shoulder at five pixels, palm ten pixels along the raised arm.
        float yaw = Mth.rotLerp(f.partial(), user.yBodyRotO, user.yBodyRot);
        return io.github.virtuouz.slop.magic.client.StaffBody.socket(
                user,
                false,
                user.getPosition(f.partial())
                        .add(
                                new Vec3(side * .3125, user.isCrouching() ? 1.08 : 1.29, .63)
                                        .yRot((float) -Math.toRadians(yaw))));
    }

    public static void palm(Facets b, Frame f) {
        if (!(f.target() instanceof LivingEntity user)) return;
        Vec3 center = hand(f, user);
        double age = f.age(), scale = f.firstPerson() ? .37 : 1;
        scale *= 1 + f.shape().hits() * .23;
        double entry = spring(age / 2.4), draw = ease(1, 6.8, age);
        double turn = age * (.33 + .075 * age),
                tremble = f.simpleStaff() ? 0 : .014 * Math.sin(3 * age);
        var wheel = Radial.around(center, user.getLookAngle());
        double r = scale * entry * (.76 - .61 * draw + tremble);
        if (!f.simpleStaff()) spiral(b, center, age, scale * entry * (1.8 - 1.32 * draw), 22);
        double flare = ease(3.7, 5.7, age) * ease(8.3, 5.7, age);
        double core = scale * entry * (.15 + .125 * flare + tremble);
        if (core <= 0) return;
        if (!f.firstPerson()) {
            float yaw = Mth.rotLerp(f.partial(), user.yBodyRotO, user.yBodyRot);
            int sign = -1;
            Vec3 side = new Vec3(sign, 0, 0).yRot((float) -Math.toRadians(yaw));
            Vec3 back = new Vec3(0, 0, -1).yRot((float) -Math.toRadians(yaw));
            gather(b, f, center, side, back, turn, scale * entry, draw);
        }
        orb(b, center, core, BLACK);
        wheel.whirl(b, 4, turn, 2.5, core * .42, r, .071 * scale * entry, BLACK);
        wheel.whirl(b, 4, turn + .24, 2.5, core * .6, r * 1.15, .024 * scale * entry, EDGE);
        wheel.whirl(b, 3, -turn, 2, core * .9, core * 1.38, .023 * scale, EDGE);
        star(b, center, scale * entry * (.11 + .35 * flare), 9, EDGE);
    }

    // Keep the outer blades on the free side, clear of the aiming line.
    private static void gather(
            Facets b,
            Frame f,
            Vec3 palm,
            Vec3 side,
            Vec3 back,
            double turn,
            double size,
            double draw) {
        double reach = size * (1.24 - .52 * draw);
        for (int arm = 0; arm < (f.simpleStaff() ? 2 : 4); arm++) {
            Vec3 last = palm;
            for (int j = 1; j <= 8; j++) {
                double t = j / 8., angle = turn + arm * Math.PI / 2 + t * 2.5;
                double radius = reach * t;
                Vec3 p =
                        palm.add(side.scale(radius * (.84 + .34 * Math.cos(angle))))
                                .add(back.scale(radius * (.64 - .59 * Math.cos(angle))))
                                .add(0, radius * .62 * Math.sin(angle), 0);
                double w = .071 * size * Math.sin(Math.PI * t);
                b.shaft(
                        last,
                        p,
                        .071 * size * Math.sin(Math.PI * (t - .125)),
                        w,
                        arm % 2 == 0 ? BLACK : BODY);
                if (!f.simpleStaff()) {
                    Vec3 lip = side.scale(w);
                    b.shaft(last.add(lip), p.add(lip), w * .24, w * .12, EDGE);
                }
                last = p;
            }
        }
        if (f.simpleStaff()) return;
        Vec3 feet = f.at().add(0, .04, 0);
        for (int i = 0; i < 26; i++) {
            double t = (i * .618 + f.age() * .115) % 1;
            double angle = i * 2.4 + t * 1.65;
            double radius = size * (1.35 + .62 * Math.sin(i * 3.7));
            Vec3 radial = side.scale(Math.cos(angle)).add(back.scale(Math.sin(angle)));
            Vec3 p =
                    feet.add(radial.scale(radius))
                            .lerp(palm, t * t)
                            .add(side.scale(.48 * Math.sin(Math.PI * t)));
            double width = .041 * size * Math.sin(Math.PI * t);
            b.shaft(
                    p,
                    p.add(radial.scale(width * 3)).add(0, -width * t * 2, 0),
                    width,
                    0,
                    i % 3 == 0 ? BLOOD : BLACK);
        }
    }

    private static void star(Facets b, Vec3 at, double radius, int count, int color) {
        for (int i = 0; i < count; i++) {
            Vec3 axis = UP.zRot(i * 2.39f + .6f).yRot(i * 1.77f);
            b.shaft(
                    at.subtract(axis.scale(radius * .12)),
                    at.add(axis.scale(radius * (.74 + .26 * Math.sin(i * 7)))),
                    radius * .155,
                    0,
                    i % 4 == 0 ? color : BLOOD);
        }
    }

    private static void arc(
            Facets b, Vec3 start, Vec3 end, double spread, double age, double seed, double size) {
        lightning(start, end, age, seed, spread, size, (a, z, l, r) -> ribbon(b, a, z, l, r));
    }

    private static void spiral(Facets b, Vec3 center, double age, double radius, int count) {
        for (int i = 0; i < count; i++) {
            double t = (i * .618 + age * .063) % 1, angle = i * 2.4 + t * 3.7, r = radius * (1 - t);
            Vec3 q =
                    center.add(
                            r * Math.sin(angle),
                            r * (.52 * Math.sin(i * 13) - .24),
                            r * Math.cos(angle));
            Vec3 tail = q.add(-r * .146 * Math.cos(angle), -.036, r * .146 * Math.sin(angle));
            b.shaft(
                    tail,
                    q,
                    0,
                    radius * Math.sin(Math.PI * t) * (i % 3 == 0 ? .016 : .009),
                    i % 3 == 0 ? BLACK : EDGE);
        }
    }

    private static void pulse(Facets b, Vec3 from, Vec3 end, double time, double r) {
        double t = ease(0, 1, time);
        Vec3 mid = from.lerp(end, t);
        double width = r * Math.sin(t * Math.PI);
        ribbon(b, from.lerp(end, Math.max(0, t - .26)), mid, 0, width);
        ribbon(b, mid, from.lerp(end, Math.min(1, t + .16)), width, 0);
    }

    public static void blast(Facets b, Frame f) {
        if (!(f.world().getEntity(f.view().owner()) instanceof LivingEntity user)) return;
        Vec3 root = hand(f, user), end = f.shape().at().add(f.shape().way());
        boolean own = !f.camera().isDetached() && f.camera().getEntity() == user;
        double k = f.shape().health(), age = f.age(), r = .123 * k * (own ? .62 : 1);
        double heat = ease(3, 1.6, age);
        if (age < .8 && !f.simpleStaff()) orb(b, root, r * .55 * ease(.8, 0, age), HOT);
        if (heat > 0) {
            ribbon(b, root, end, r * heat * (own ? .27 : .76), r * heat);
            star(b, root, r * (own ? 1.35 : 3.4) * heat * (1 + .24 * Math.sin(age * 3)), 9, BLOOD);
            pulse(b, root, end, age / 2, r * 1.55);
        }
        for (int i = 0; i < (f.simpleStaff() ? 1 : (int) (k * 3)); i++)
            arc(b, root, end, (.09 + .068 * i) * k, age, i * 2, r * .24 * ease(4, 2.4, age));
        if (!f.simpleStaff()) {
            double travel = ease(0, 3.8, age);
            Radial.around(root.lerp(end, travel), end.subtract(root).normalize())
                    .whirl(
                            b,
                            6,
                            age * .58,
                            1.2,
                            .18,
                            .48 * k,
                            .044 * Math.sin(Math.PI * travel),
                            BLOOD);
        }
        var wheel = Radial.around(root, user.getLookAngle());
        double scale = own ? .37 : 1;
        double radius = k * scale * (.12 + .63 * ease(0, 4.7, age));
        b.opacity((int) (230 * ease(4, 1, age)));
        wheel.whirl(b, 9, age * .13, .84, radius, radius * 1.24, scale * .09, BLACK);
    }

    public static void pressure(Facets b, Frame f) {
        if (f.simpleStaff()) return;
        Vec3 origin = f.at().add(0, .07, 0),
                back = f.shape().way().normalize(),
                side = back.cross(UP);
        double t = f.age() / (f.left() + f.age());
        for (int i = 0; i < 18; i++) {
            double phase = ease(0, 1, t * (1 + .24 * Math.sin(i)));
            Vec3 d = back.scale(-.5 + Math.sin(i * 7)).add(side.scale(Math.cos(i * 4)));
            Vec3 tip =
                    origin.add(d.scale(.25 + 1.25 * phase))
                            .add(0, .25 * Math.sin(phase * Math.PI), 0);
            b.shaft(
                    tip.subtract(d.scale(.31 * (1 - phase))),
                    tip,
                    .038 * (1 - phase),
                    0,
                    i % 2 == 0 ? BLACK : BLOOD);
        }
    }

    public static void blink(Facets b, Frame f) {
        boolean arrive = f.shape().painter().getPath().equals("arrival");
        if (arrive) {
            impact(b, f);
            if (f.age() < 2 && f.at().distanceToSqr(b.eye()) > 1)
                star(b, f.at(), spring(f.age() / .8) * ease(2, .8, f.age()), 13, EDGE);
            return;
        }
        Vec3 back = f.shape().way().scale(-1), side = back.cross(UP);
        double t = ease(2, 11, f.age());
        b.opacity((int) (196 * (1 - t)));
        for (int i = 0; i < 32; i++) {
            double y = i * .056, w = y < .72 ? .23 : y < 1.45 ? .46 : .25;
            Vec3 p =
                    f.at().add(0, y - .94 + t * t * .65 + .068 * Math.sin(i + f.age()), 0)
                            .add(back.scale(t * (.5 + .48 * Math.sin(i * 9))));
            if (i % 5 == 0) continue;
            b.shaft(
                    p.subtract(side.scale(w)),
                    p.add(side.scale(w)),
                    .042,
                    .021,
                    i % 4 == 1 ? EDGE : BODY);
        }
    }

    private static final Vec3[][] CORE = new Vec3[9][13];

    static {
        for (int row = 0; row <= 8; row++)
            for (int i = 0; i <= 12; i++) CORE[row][i] = vertex(row, i);
    }

    // A shaft has a square section. Join circular latitude bands for the large core.
    private static void sphere(Facets b, Vec3 center, double radius) {
        for (int row = 0; row < 8; row++) {
            Vec3 a = center.add(CORE[row][0].scale(radius));
            Vec3 z = center.add(CORE[row + 1][0].scale(radius));
            for (int i = 1; i <= 12; i++) {
                Vec3 c = center.add(CORE[row][i].scale(radius));
                Vec3 d = center.add(CORE[row + 1][i].scale(radius));
                b.face(a, c, d, z, BLACK);
                a = c;
                z = d;
            }
        }
    }

    public static void collapse(Facets b, Frame f) {
        double age = f.age();
        Vec3 at = f.at();
        if (age < 10) {
            if (age < 2 && !f.simpleStaff()) {
                b.opacity((int) (182 * (1 - age / 2)));
                double radius = 2.25 * ease(2, 0, age);
                sphere(b, at, radius);
                Radial.around(at, UP.zRot(.56f))
                        .whirl(
                                b,
                                5,
                                age * .66,
                                2,
                                radius * .87,
                                radius * 1.18,
                                .04 * radius,
                                BLOOD);
            }
            b.opacity(255);
            double hush = .17 + .054 * Math.sin(2.4 * age) + .18 * ease(7, 10, age);
            star(b, at, hush, 7, BODY);
            if (!f.simpleStaff())
                Radial.around(at, UP.zRot(.86f))
                        .whirl(b, 3, age * .66, 2, hush, hush * 2, .025, EDGE);
            return;
        }
        double t = (age - 10) / 16;
        if (!f.simpleStaff() && t < .46) {
            for (int i = 0; i < 7; i++) {
                double angle = i * 2.4;
                Vec3 edge = at.add(Math.sin(angle) * 5, 1.2 + Math.cos(i * 5), Math.cos(angle) * 5);
                arc(b, at, edge, .42, age, i, .074 * ease(.46, .09, t));
            }
        }
        if (t < .16) star(b, at, 4.1 * spring(t / .07) * ease(.16, .07, t), 23, BODY);
        b.opacity((int) (255 * (1 - t)));
        for (int i = 0; i < (f.simpleStaff() ? 12 : 58); i++) {
            Vec3 d = UP.zRot(i * 2.39f).yRot(i * 1.44f);
            if (i % 3 != 0) d = new Vec3(d.x, Math.abs(d.y), d.z);
            Vec3 tip =
                    at.add(d.scale((7.9 + 2.6 * Math.sin(i * 11)) * travel(t, 3) * 3.1))
                            .add(0, -3 * t * t, 0);
            b.shaft(
                    tip.lerp(at, .67 * ease(1, .1, t)),
                    tip,
                    (.138 + .071 * Math.cos(i)) * (1 - t),
                    0,
                    i % 3 == 1 ? BLOOD : BLACK);
        }
        if (!f.simpleStaff())
            Radial.around(at, UP)
                    .whirl(b, 12, t, 1.2, 5.5 * spring(t), 8.5 * spring(t), .14 * (1 - t), EDGE);
    }

    // Adjacent strips outline the black core even when looking down the line.
    private static void ribbon(Facets b, Vec3 from, Vec3 end, double start, double finish) {
        Vec3 normal = end.subtract(from).cross(from.subtract(b.eye())).normalize();
        if (normal.lengthSqr() == 0) normal = UP;
        Vec3 a = normal.scale(start), z = normal.scale(finish);
        b.face(from.add(a), end.add(z), end.subtract(z), from.subtract(a), BLACK);
        for (int sign : new int[] {-1, 1}) {
            b.face(
                    from.add(a.scale(sign)),
                    end.add(z.scale(sign)),
                    end.add(z.scale(sign * 1.19)),
                    from.add(a.scale(sign * 1.19)),
                    EDGE);
        }
    }

    public static void splinters(Facets b, Frame f) {
        double age = f.age(), k = f.shape().health();
        Vec3 at = f.shape().at(), way = f.shape().way(), side = way.cross(UP).normalize();
        double burst = spring(age / .8) * ease(2.4, .75, age);
        if (age < .85 && !f.simpleStaff()) orb(b, at, .14 * k * ease(.85, 0, age), HOT);
        if (burst > 0) star(b, at, 1.04 * k * burst, 17, EDGE);
        for (int i = 0; i < (f.simpleStaff() ? 10 : k > 1 ? 48 : 32); i++) {
            boolean ray = i < ((int) (k * 6));
            if (ray ? age >= 5 : age < 1) continue;
            double seed = i * 2.39 + f.shape().number() * .37;
            Vec3 d =
                    way.scale(.7 + .53 * Math.sin(seed * 3))
                            .add(side.scale(Math.sin(seed) * 1.7))
                            .add(0, .74 + .95 * Math.cos(seed * 1.7), 0)
                            .normalize();
            double length = (2.5 + .5 * Math.sin(seed * 7)) * k;
            double time = ray ? age : age - 1;
            double fade = ease((ray ? 4.6 : 6.2) + .4 * Math.sin(seed), ray ? 1 : 3, time);
            double drag = ray ? .87 : .27;
            Vec3 velocity = d.scale(length * (ray ? .89 : .32));
            Vec3 point = fragment(at, velocity, time, drag, ray ? .034 : .082);
            Vec3 tail =
                    fragment(
                            at,
                            velocity,
                            Math.max(0, time - (ray ? 1.65 : .42)),
                            drag,
                            ray ? .034 : .082);
            b.opacity((int) (255 * fade));
            b.shaft(tail, point, k * (ray ? .069 : .03) * fade, 0, i % 3 == 0 ? BLOOD : EDGE);
        }
    }

    private static void orb(Facets b, Vec3 at, double r, int color) {
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * (i / 8. - .5), z = a + Math.PI / 8;
            b.shaft(
                    at.add(0, r * Math.sin(a), 0),
                    at.add(0, r * Math.sin(z), 0),
                    r * Math.cos(a),
                    r * Math.cos(z),
                    color);
        }
    }

    public static void beam(Facets b, Frame f) {
        if (!(f.world().getEntity(f.view().owner()) instanceof LivingEntity user)) return;
        Vec3 end = f.shape().at().add(f.shape().way());
        int side = 1;
        Vec3 from =
                user.getPosition(f.partial())
                        .add(
                                new Vec3(side * .4, 1.38, .59)
                                        .yRot(
                                                (float)
                                                        -Math.toRadians(
                                                                Mth.rotLerp(
                                                                        f.partial(),
                                                                        user.yBodyRotO,
                                                                        user.yBodyRot))));
        boolean own = !f.camera().isDetached() && f.camera().getEntity() == user;
        from = io.github.virtuouz.slop.magic.client.StaffBody.socket(user, true, from);
        if (own) {
            double zoom =
                    1 / (Math.tan(Math.toRadians(35)) * RenderSystem.getProjectionMatrix().m11());
            from =
                    b.eye()
                            .add(new Vec3(f.camera().getLookVector()).scale(.8))
                            .add(new Vec3(f.camera().getLeftVector()).scale(side * .705 * zoom))
                            .add(new Vec3(f.camera().getUpVector()).scale(-.197 * zoom));
        }
        double age = f.age(), strength = spring((age - 11.8) / 2.7) * ease(28, 20, age);
        double r =
                (.014 * ease(0, 4, age) + (.316 + .028 * Math.sin(age * 2)) * strength)
                        * ease(29, 24, age);
        if (!f.simpleStaff()) spiral(b, from, age, (own ? .18 : .74) * ease(14, 10, age), 14);
        orb(b, from, (.026 + .18 * spring(age / 12)) * (own ? .24 : 1) * ease(26, 20, age), BODY);
        double whole = ease(25, 21, age);
        if (whole > 0) ribbon(b, from, end, (own ? .13 : .85) * r * whole, r * whole);
        if (strength <= 0) return;
        if (!f.simpleStaff()) {
            pulse(b, from, end, (age - 12) / 3, r * 1.4);
            for (int j = 0; j < 4; j++)
                arc(b, from, end, (own ? .14 : .36) * (1 + j * .32), age, j * 3, .048 * strength);
        }
        if (f.shape().way().lengthSqr() >= 576 - .001) return;
        Vec3 axis = f.shape().way().normalize();
        star(
                b,
                end.subtract(axis.scale(.21)),
                (1.08 + .26 * Math.sin(age * 2.4)) * strength,
                14,
                EDGE);
        var ring = Radial.around(end, axis);
        for (int j = 0; j < 12; j++) {
            double t = (age * .21 + j * .618) % 1;
            Vec3 p =
                    ring.point(j * 2.4 + age * .19, 1.55 * spring(t))
                            .subtract(axis.scale(.1 + .8 * t));
            b.shaft(
                    p.lerp(end, .52 * (1 - t)),
                    p,
                    .106 * strength * Math.sin(Math.PI * t),
                    0,
                    EDGE);
        }
    }

    public static void toss(Facets b, Frame f) {
        if (!(f.world().getEntity(f.view().owner()) instanceof LivingEntity user)) return;
        double t = ease(.6, 6, f.age());
        if (!f.simpleStaff() && t < 1)
            spiral(
                    b,
                    hand(f, user),
                    f.age() * 4,
                    (f.camera().isDetached() ? .82 : .23) * (1 - t),
                    14);
        Vec3 at =
                hand(f, user)
                        .lerp(f.shape().at().add(f.shape().way()), t)
                        .add(0, Math.sin(t * Math.PI) * .55, 0);
        orb(b, at, .16 * spring(f.age() / 1.6), BLACK);
        Radial.around(at, f.shape().way().normalize()).whirl(b, 3, t * 10, 2, .14, .26, .045, EDGE);
    }

    public static void doom(Facets b, Frame f) {
        double t = f.age(), k = spring(t / 10) * ease(95, 89, t) * (1 + .042 * Math.sin(t * .87));
        if (k <= 0) return;
        Vec3 at = f.at();
        // Let someone walking out of the center see their footing.
        if (at.distanceToSqr(b.eye()) < 2.25) {
            b.opacity(84);
            Radial.around(at, UP).whirl(b, 5, t * .085, 1.7, 1.6, 5.8, .045, BLOOD);
            return;
        }
        if (!f.simpleStaff()) {
            spiral(b, at, t, 5.5 * k, 55);
            b.opacity(60);
            sphere(b, at, 1.06 * k);
            b.opacity(255);
        }
        sphere(b, at, .74 * k);
        for (int i = 0; i < 3; i++) {
            var ring = Radial.around(at, UP.zRot(.42f + i * .69f).yRot((float) (t * .036 + i)));
            ring.whirl(b, 4, t * .19 + i, 1.85, .78 * k, 1.22 * k, .084 * k, i == 0 ? EDGE : BLOOD);
        }
        var flat = Radial.around(at, UP);
        b.opacity(148);
        flat.whirl(b, 6, t * .085, 2.05, .7 * k, 5.8 * k, .065 * k, BLOOD);
        for (int i = 0; i < (f.simpleStaff() ? 8 : 24); i++) {
            double d = (i * .61 + t * .041) % 1;
            Vec3 p = flat.point(i * 2.39 + d, 5 * k * (1 - d)).add(0, k * Math.sin(i) * (1 - d), 0);
            b.shaft(p, p.lerp(at, .12), .03 * k * Math.sin(d * Math.PI), 0, EDGE);
        }
    }

    public static void impact(Facets b, Frame f) {
        double t = f.age() / (f.age() + f.left());
        for (int i = 0; i < (f.simpleStaff() ? 8 : 24); i++) {
            Vec3 d = UP.zRot(i * 2.11f).yRot(i * 1.33f);
            Vec3 point = f.at().add(d.scale(f.shape().width() * Math.sqrt(t)));
            if (point.distanceToSqr(b.eye()) < .36) continue;
            b.shaft(
                    point.subtract(d.scale(.45 * (1 - t))),
                    point,
                    .094 * (1 - t),
                    0,
                    i % 3 == 0 ? BLACK : EDGE);
        }
    }

    private static Vec3 vertex(int row, int col) {
        double lat = Math.PI * (row / 8.0 - .5), angle = (col + .5 * (row % 2)) * Math.PI / 6;
        return new Vec3(
                Math.cos(lat) * Math.cos(angle), Math.sin(lat), Math.cos(lat) * Math.sin(angle));
    }

    // One narrow face along a seam instead of a capped solid for every edge.
    private static void seam(Facets b, Vec3 a, Vec3 z, double width, int color) {
        Vec3 side = z.subtract(a).cross(a.subtract(b.eye())).normalize().scale(width);
        b.face(a.add(side), z.add(side), z.subtract(side), a.subtract(side), color);
    }

    /** Independent tapered strips expanding away from the axis. Leave the center clear. */
    private static void spray(
            Facets b, Vec3 origin, Vec3 axis, double t, double force, boolean simple) {
        if (t >= 6.8) return;
        var wheel = Radial.around(origin, axis);
        for (int i = 0; i < (simple ? 9 : 23); i++) {
            double age = t - .13 * (i % 4);
            double life = 5.85 + .54 * Math.sin(17 * i);
            if (age <= 0 || age >= life) continue;
            double u = age / life;
            double grow = 1 - Math.pow(1 - u, 3);
            double fade = ease(1, .49, u);
            double length = force * (1.95 + .83 * Math.sin(7.8 * i) + .44 * Math.cos(i * 2.9));
            double angle = i * 2.4 + .19 * Math.sin(i * 1.2 + u * 3);
            Vec3 out = wheel.side().scale(Math.cos(angle)).add(wheel.up().scale(Math.sin(angle)));
            double spread = .25 + .18 * Math.sin(i * 3.3) + .14 * (i % 3);
            Vec3 ray = axis.add(out.scale(spread)).scale(length * grow);
            Vec3 base = origin.add(out.scale(.09 + .12 * grow));
            Vec3 start = base.add(ray.scale(u * u * .88));
            Vec3 tip = base.add(ray);
            Vec3 mid = start.lerp(tip, .32 + .23 * Math.sin(i * 6.9));
            Vec3 side =
                    ray.cross(mid.subtract(b.eye()))
                            .normalize()
                            .scale(
                                    force
                                            * (.055 + .026 * Math.cos(i * 3.5))
                                            * fade
                                            * spring(age / .92));
            mid = mid.add(side.scale(.84 * Math.sin(i * 4.1 + age)));
            Vec3 lip = mid.add(side);
            b.opacity((int) (223 * fade));
            b.face(start, lip, tip, mid.subtract(side), i % 4 == 0 ? BODY : BLACK);
            b.face(start, mid.add(side.scale(1.28)), tip, lip, i % 3 == 0 ? EDGE : BLOOD);
        }
    }

    /** The shell and each contact have independent lifetimes, even on the last hit. */
    public static void counter(Facets b, Frame f) {
        Vec3 center = f.shape().at(), n = f.shape().way();
        double age = f.age(), t = Math.max(0, age - 2);
        boolean all = f.shape().hits() == 0, small = f.shape().health() < 1;
        double force = (1.36 - .18 * f.shape().hits()) * (small ? .56 : 1);
        boolean inside = b.eye().distanceToSqr(center) < 1.44;
        double dent = (.07 + .32 * ease(0, 1.55, age)) * ease(2.5, 1.55, age);
        Vec3 at = center.add(n.scale(1.14 - dent));
        var wheel = Radial.around(at, n);
        if (!inside && age < 3) {
            Vec3 last = wheel.point(0, .54 * force);
            for (int i = 1; i <= 12; i++) {
                Vec3 edge = wheel.point(i * Math.PI / 6, .54 * force).add(n.scale(dent - .11));
                b.opacity((int) (170 * ease(3, 1.6, age)));
                b.face(last, edge, at, last, i % 2 == 0 ? BLACK : BLOOD);
                seam(b, edge, at, .011, BLOOD);
                last = edge;
            }
        }
        if (t <= 0) return;
        if (!inside) spray(b, center.add(n.scale(f.shape().width())), n, t, force, f.simpleStaff());
        if (f.simpleStaff()) return;
        Vec3 flat = n.multiply(1, 0, 1).normalize();
        int count = all ? 42 : small ? 10 : 21;
        for (int i = 0; i < count; i++) {
            double k = ease(12 - i % 4, 3, t), angle = i * 2.4;
            boolean ground = all || i % 3 == 0;
            Vec3 d =
                    all
                            ? new Vec3(Math.sin(angle), 0, Math.cos(angle))
                            : wheel.point(angle, .35 + .4 * Math.sin(i))
                                    .subtract(at)
                                    .add(n)
                                    .normalize();
            if (ground && !all) d = flat.yRot((float) (.88 * Math.sin(i * 13)));
            Vec3 start = center.add(d.scale(1.1));
            if (ground) start = start.add(0, -.94, 0);
            Vec3 v =
                    all
                            ? d.scale(.65 + .18 * Math.sin(i * 5))
                                    .add(0, .15 + .075 * Math.sin(angle * 3), 0)
                            : d.scale(force * (.39 + .31 * Math.sin(i * 5)))
                                    .add(0, ground ? .18 : .25, 0);
            Vec3 p = fragment(start, v, t, .13, .049);
            if (p.distanceToSqr(b.eye()) < .7) continue;
            b.opacity((int) (245 * k));
            Vec3 side = wheel.point(angle + t * .46, .078 * k).subtract(at);
            Vec3 end = p.subtract(v.scale(k * 1.05));
            b.face(p, end.add(side), end.subtract(side), p, i % 2 == 0 ? BLACK : BODY);
            seam(b, p, end.add(side), .009 * k, EDGE);
        }
    }

    public static void bubble(Facets b, Frame f) {
        boolean prison = f.shape().height() > 0;
        int color = prison ? BODY : BLOOD;
        double r = f.shape().width(), h = prison ? f.shape().height() / 2 : 1;
        Vec3 center = f.at().add(0, h, 0);
        int hits = f.shape().hits();
        double split = hits == 0 ? ease(2, 11, f.age()) : 0;
        if (f.firstPerson()) {
            rim(b, f, hits, split, color);
            return;
        }
        if (prison) {
            for (int j = 0; j < 9; j++) {
                double angle = j * Math.PI * 2 / 9 + .09 * Math.sin(f.age() * .23 + j);
                Vec3 foot = f.at().add(r * Math.cos(angle), 0, r * Math.sin(angle));
                double rise =
                        spring((f.age() - j % 3) / 7)
                                * (.96 + .04 * Math.sin(f.age() * .65 + j))
                                * ease(0, 6, f.left());
                Vec3 tip = foot.add(0, 2 * h * rise, 0);
                if (rise > 0) {
                    b.shaft(foot, tip, .092, .043, BLACK);
                    Vec3 lip = foot.subtract(f.at()).normalize().scale(.081);
                    b.shaft(foot.add(lip), tip.add(lip.scale(.5)), .018, .011, EDGE);
                    b.shaft(tip, tip.add(0, .22, 0), .06, 0, BLOOD);
                }
            }
        } else if (f.age() < 5 && f.shape().way().lengthSqr() > .1) {
            star(
                    b,
                    center.add(f.shape().way().normalize().scale(r)),
                    .68 * spring(f.age() / .7) * ease(5, 1, f.age()),
                    12,
                    EDGE);
        }
        Vec3 view = b.eye().subtract(center).normalize();
        double clock = f.world().getGameTime() + (double) f.partial();
        double phase = Math.cos(Math.PI * ease(0, 9, f.age()));
        boolean struck = !prison && f.shape().way().lengthSqr() > .1;
        double brightness = !prison && hits == 1 ? .75 + .25 * Math.cos(clock * 1.6) : 1;
        if (struck && hits == 1) {
            Vec3 normal = f.shape().way().normalize();
            Vec3 tangent =
                    normal.cross(Math.abs(normal.y) < .9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0))
                            .normalize();
            Vec3 across = normal.cross(tangent);
            Vec3 axes = new Vec3(r, h + .18, r);
            for (int branch = 0; branch < 3; branch++) {
                Vec3 old = center.add(normal.multiply(axes));
                b.opacity((int) (245 * brightness));
                for (int j = 1; j <= 16; j++) {
                    double arc = j * Math.PI / 24,
                            angle = branch * 2.094 + .065 * Math.sin(j * 17 + branch);
                    Vec3 dir = tangent.scale(Math.cos(angle)).add(across.scale(Math.sin(angle)));
                    Vec3 end =
                            center.add(
                                    normal.scale(Math.cos(arc))
                                            .add(dir.scale(Math.sin(arc)))
                                            .multiply(axes));
                    seam(b, old, end, .022, BLACK);
                    seam(b, old, end, .009, EDGE);
                    old = end;
                }
            }
        }
        for (int i = 0; i < 12; i++) {
            if (prison && hits > 0 && i / 4 >= hits) continue;
            for (int row = 0; row < 8; row++) {
                Vec3 a = CORE[row][i], z = CORE[row + 1][i + 1];
                Vec3 mid = a.add(z).normalize();
                double light =
                        ease(8, 0, f.age()) * Math.pow(Math.max(0, mid.dot(f.shape().way())), 6);
                // A travelling deformation of the surviving facets, never a separate hoop.
                double ripple =
                        struck
                                ? ease(.38, 0, Math.abs(mid.dot(f.shape().way()) - phase))
                                        * ease(9, 6, f.age())
                                : 0;
                double wave = Math.sin(clock * .33 + row + i * .61);
                double near = mid.dot(view);
                double clear = prison ? 1 : 1 - .84 * ease(-.14, .65, near);
                double dent =
                        prison
                                ? 0
                                : light
                                        * (.08 + .25 * ease(0, 1.5, f.age()))
                                        * ease(2.5, 1.5, f.age());
                Vec3 scale = new Vec3(r, h + .18, r).scale(1 + .018 * wave - dent + .068 * ripple);
                Vec3 shift =
                        mid.scale(split * (1.2 + .6 * Math.sin(i * 13 + row)))
                                .add(0, -split * split, 0);
                Vec3 p = center.add(shift);
                Vec3 one = p.add(a.multiply(scale)),
                        two = p.add(CORE[row][i + 1].multiply(scale)),
                        three = p.add(z.multiply(scale)),
                        four = p.add(CORE[row + 1][i].multiply(scale));
                int tint =
                        net.minecraft.util.FastColor.ARGB32.lerp(
                                (float) Math.clamp(light + .33 + .32 * wave, 0, 1), color, EDGE);
                b.opacity(
                        (int)
                                (((22 + 10 * wave) * clear + 170 * light)
                                        * brightness
                                        * (1 - split)));
                b.face(one, two, three, hits == 0 ? one : four, tint);
                b.opacity(
                        (int)
                                (((106 + 55 * wave) * clear + 140 * light)
                                        * brightness
                                        * (1 - split)));
                if (prison) {
                    b.shaft(one, two, .010, .011, tint);
                    b.shaft(two, three, .011, .010, tint);
                } else {
                    b.opacity(
                            (int)
                                    (((154 + 37 * wave) * clear + 110 * ripple)
                                            * brightness
                                            * (1 - split)));
                    int seamColor =
                            net.minecraft.util.FastColor.ARGB32.lerp((float) ripple, BODY, EDGE);
                    double width = .014 + .013 * ripple;
                    seam(b, one, two, width, seamColor);
                    seam(b, two, three, width, seamColor);
                    if (hits < 3 && i % 4 == 3) seam(b, one, three, .013, BLACK);
                }
            }
        }
    }

    private static void rim(Facets b, Frame f, int hits, double split, int color) {
        var projection = RenderSystem.getProjectionMatrix();
        Vec3 eye = b.eye().add(new Vec3(f.camera().getLookVector()));
        Vec3 side = new Vec3(f.camera().getLeftVector()), up = new Vec3(f.camera().getUpVector());
        for (int i = 0; i < 36; i++) {
            if (hits > 0 && i / 12 >= hits) continue;
            double a = i * Math.PI / 18, z = (i + 1) * Math.PI / 18;
            Vec3 first =
                    side.scale(Math.cos(a) / projection.m00())
                            .add(up.scale(Math.sin(a) / projection.m11()));
            Vec3 last =
                    side.scale(Math.cos(z) / projection.m00())
                            .add(up.scale(Math.sin(z) / projection.m11()));
            double r = .84 + .4 * split + .014 * Math.sin(i + f.age() * .49);
            Vec3 p = eye.add(first.scale(r)), q = eye.add(last.scale(r));
            b.opacity((int) ((1 - split) * (68 + 100 * ease(7, 0, f.age()))));
            b.face(p, q, eye.add(last.scale(r + .28)), eye.add(first.scale(r + .28)), color);
            b.shaft(p, q, .004, .009, color);
        }
    }
}
