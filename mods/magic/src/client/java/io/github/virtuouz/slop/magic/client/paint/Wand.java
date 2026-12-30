package io.github.virtuouz.slop.magic.client.paint;

import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.core.client.look.Facets.Patch;
import io.github.virtuouz.slop.core.client.look.Facets.Section;
import io.github.virtuouz.slop.magic.client.SpellPainters.Frame;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The wand's light and the iron it drives through a target. */
public final class Wand {
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private Wand() {}

    public static void fireball(Facets b, Frame f) {
        Vec3 way = f.shape().way().normalize();
        Vec3 tip = f.at().add(f.shape().way().scale(f.age()));
        Vec3 side = Math.abs(way.y) > .99 ? new Vec3(1, 0, 0) : way.cross(UP).normalize();
        Vec3 up = side.cross(way);
        b.shaft(tip.subtract(way.scale(.25)), tip, .11, .25, 0xffbd46);
        b.shaft(tip, tip.add(way.scale(.21)), .25, .16, 0xffe577);
        b.shaft(tip.add(way.scale(.21)), tip.add(way.scale(.26)), .16, 0, 0xfff4b4);
        for (int i = 0; i < (f.simple() ? 4 : 8); i++) {
            double angle = i * 2.4 + (f.quiet() ? 0 : f.shape().height() + f.age());
            Vec3 rim = side.scale(.23 * Math.cos(angle)).add(up.scale(.23 * Math.sin(angle)));
            Vec3 root = tip.add(rim);
            b.shaft(
                    root,
                    root.subtract(way.scale(.4 + .22 * (i % 3))).add(rim.scale(.32)),
                    .088,
                    0,
                    i % 2 == 0 ? f.color() : 0xff9e25);
        }
    }

    public static void ring(Facets b, Frame f) {
        double r = f.shape().width() * Math.min(1, f.age() / 7);
        double width = .073 * f.left() / 9;
        int n = f.simple() ? 24 : 48;
        Vec3 last = f.at().add(r, 0, 0);
        for (int i = 1; i <= n; i++) {
            double angle = i * Math.PI * 2 / n;
            Vec3 next = f.at().add(r * Math.cos(angle), 0, r * Math.sin(angle));
            b.shaft(last, next, width, width, f.color());
            if (i % 4 == 0) b.shaft(next, next.add(0, width * 7, 0), width, 0, f.binding());
            last = next;
        }
    }

    public static void flare(Facets b, Frame f) {
        ring(b, f);
        for (int i = 0; i < 14; i++) {
            Vec3 dir = new Vec3(1, 0, 0).zRot((i % 5 - 2) * .51f).yRot(i * 2.4f);
            Vec3 end = f.at().add(dir.scale(f.shape().width() * f.age() / 9));
            b.shaft(
                    end.subtract(dir.scale(.64)),
                    end,
                    .12 * f.left() / 9,
                    0,
                    i % 2 == 0 ? f.color() : 0xffc84a);
        }
    }

    public static void spirits(Facets b, Frame f) {
        Vec3 aim = f.shape().way();
        Vec3 side = Math.abs(aim.y) > .99 ? new Vec3(1, 0, 0) : aim.cross(UP).normalize();
        Vec3 up = side.cross(aim);
        double travel = f.age() / 9;
        for (int i = -3; i <= 3; i++) {
            Vec3 dir = aim.add(side.scale(i * .24)).normalize();
            Vec3 tip =
                    f.at().add(dir.scale(travel * f.shape().width()))
                            .add(up.scale(.19 * Math.sin(i + travel * 6)));
            if (tip.distanceToSqr(b.eye()) < .6) continue;
            double width = .14 * Math.min(1, f.left() / 3);
            Vec3 neck = tip.subtract(dir.scale(.22));
            Vec3 last = neck;
            for (int j = 1; j <= 5; j++) {
                double wave = f.quiet() ? 0 : Math.sin(i + travel * 6 - j * .75);
                Vec3 next = neck.subtract(dir.scale(j * .16)).add(up.scale(.13 * wave));
                b.shaft(
                        last,
                        next,
                        width * (6 - j) / 7,
                        width * (5 - j) / 7,
                        j < 3 ? 0x3cb4a5 : 0x316a81);
                last = next;
            }
            b.shaft(neck, tip, width * .6, width, f.color());
            b.shaft(tip, tip.add(dir.scale(width)), width, width * .54, f.binding());
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec3 mark = tip.add(side.scale(sign * width * .58)).add(up.scale(.04));
                b.shaft(
                        mark.subtract(dir.scale(width * .45)),
                        mark.add(dir.scale(width * .93)),
                        width * .32,
                        width * .16,
                        0x18223b);
            }
        }
    }

    public static void bolt(Facets b, Frame f) {
        Vec3 tip = f.at().add(f.shape().way().scale(f.age()));
        Vec3 way = f.shape().way().normalize();
        Vec3 root = tip.subtract(way.scale(f.simple() ? .52 : 1.25));
        double width = f.shape().width() * .081;
        b.shaft(root, tip, .002, width, f.color());
        b.shaft(tip, tip.add(way.scale(.27)), width, 0, f.binding());
    }

    public static void flight(Facets b, Frame f) {
        Vec3 way = f.shape().way().normalize();
        Vec3 tip = f.at().add(f.shape().way().scale(f.age()));
        double flown = f.shape().height() + f.shape().way().length() * f.age();
        double length = Math.min(1.95, Math.min(.72 + flown * .65, tip.distanceTo(b.eye()) * .44));
        Vec3 head = tip.subtract(way.scale(length));
        spike(b, f, head, way, length);
    }

    public static void embedded(Facets b, Frame f) {
        Vec3 way = f.shape().way();
        spike(b, f, f.at().subtract(way.scale(1.34)), way, 1.7);
    }

    public static void pinned(Facets b, Frame f) {
        if (f.firstPerson()) return;
        Vec3 way = f.shape().way();
        double reach = f.shape().width() * .5;
        Vec3 head = f.at().add(0, f.shape().height() * .65, 0).subtract(way.scale(reach + .84));
        spike(b, f, head, way, reach * 2 + 1.18);
    }

    private static void spike(Facets b, Frame f, Vec3 head, Vec3 way, double length) {
        if (head.distanceToSqr(b.eye()) < .39) return;
        double scale = Math.min(1, head.distanceTo(b.eye()) * .32);
        Vec3 side = Math.abs(way.y) > .99 ? new Vec3(1, 0, 0) : way.cross(UP).normalize();
        Vec3 up = side.cross(way);
        f.paint(b, "iron");
        Vec3 x = side.scale(scale);
        Vec3 y = up.scale(scale);
        Section back = new Section(head, x.scale(.209), y.scale(.208));
        Vec3 rim = head.add(way.scale(.04 * scale));
        Section edge = new Section(rim, x.scale(.246), y.scale(.235));
        Vec3 start = head.add(way.scale(.183 * scale));
        Section neck = new Section(start, x.scale(.207), y.scale(.212));
        b.face(back.a(), back.b(), back.c(), back.d(), 0xffffff, new Patch(1, 9, 8, -8));
        b.join(back, edge, 0xffffff, new Patch(11, 1, 8, 1));
        b.join(edge, neck, 0xffffff, new Patch(11, 2, 8, 3));
        b.cap(neck, 0x342637);
        Vec3 seal = head.subtract(way.scale(.006 * scale));
        Vec3 scar = seal.add(x.scale(.166)).add(y.scale(.092));
        b.shaft(
                scar,
                scar.subtract(x.scale(.104)).subtract(y.scale(.062)),
                .021 * scale,
                .012 * scale,
                f.color());
        b.shaft(
                seal,
                seal.subtract(way.scale(.014 * scale)),
                .051 * scale,
                .042 * scale,
                f.binding());
        b.shaft(
                rim.add(way.scale(.032 * scale)),
                rim.add(way.scale(.069 * scale)),
                .242 * scale,
                .231 * scale,
                f.binding());

        // Crooked at the hammer marks. Keep one corner uppermost all the way to the point.
        Vec3 shank = start.subtract(way.scale(.02 * scale));
        Vec3 point = head.add(way.scale(length));
        Section last = new Section(shank, x.scale(.127), y.scale(.124));
        for (int i = 1; i < FORGE.length; i++) {
            double t = FORGE[i] / 28.0;
            Vec3 center =
                    shank.lerp(point, t)
                            .add(x.scale(KINK[i]))
                            .add(y.scale(KINK[FORGE.length - i - 1] * .82));
            double w = WIDTH[i];
            Section next =
                    new Section(
                            center,
                            x.scale(w).add(y.scale(.19 * w)),
                            y.scale(.92 * w).subtract(x.scale(.19 * w)));
            b.join(
                    last,
                    next,
                    0xffffff,
                    new Patch(1, 12 + FORGE[i - 1], i > 4 ? 2 : 4, FORGE[i] - FORGE[i - 1]));
            if (i == 1 || i == 3) {
                notch(b, f, next.a(), next.d(), x.scale(-.014), way.scale(.081 * scale));
                notch(b, f, next.b(), next.c(), x.scale(.014), way.scale(.081 * scale));
                notch(b, f, next.c(), next.d(), y.scale(.014), way.scale(.081 * scale));
            }
            if (!f.simple() && (i == 2 || i == 4 || i == 5)) {
                b.shaft(last.d(), next.d(), .012 * scale, .005 * scale, 0xd8c5b1);
                b.shaft(last.c(), next.c(), .009 * scale, .004 * scale, 0x998d84);
            }
            last = next;
        }
    }

    private static final int[] FORGE = {0, 4, 10, 15, 22, 25, 28};
    private static final double[] KINK = {0, .022, -.039, .018, -.021, .008, 0};
    private static final double[] WIDTH = {.127, .099, .111, .078, .072, .043, 0};

    private static void notch(Facets b, Frame f, Vec3 a, Vec3 d, Vec3 lift, Vec3 cut) {
        Vec3 corner = a.add(lift);
        Vec3 lip = d.add(lift).add(cut);
        b.face(corner, corner.add(cut), lip, lip.subtract(cut.scale(.52)), f.color());
        if (!f.simple()) b.shaft(corner, corner.lerp(lip, .6), .013, .006, 0xffab78);
    }

    public static void tongue(Facets b, Frame f, Vec3 root, boolean firstPerson) {
        if (!(f.target() instanceof LivingEntity caster)) return;
        f.paint(b, "tongue");
        int sign = caster.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        Vec3 ahead = caster.getViewVector(f.partial());
        Vec3 side = ahead.cross(UP).normalize().scale(sign);
        Vec3 up = side.cross(ahead).scale(sign);
        double scale = 1;
        if (firstPerson) {
            side = new Vec3(f.camera().getLeftVector()).scale(-sign);
            up = new Vec3(f.camera().getUpVector());
            ahead = new Vec3(f.camera().getLookVector());
            scale = .31;
        }
        double roll = firstPerson ? .53 : -.57;
        Vec3 wide = side.add(up.scale(roll)).normalize().scale(scale);
        Vec3 high = up.subtract(side.scale(roll)).normalize().scale(scale);
        double phase = f.age() * (f.quiet() ? .18 : .41);
        Vec3 reach = ahead.scale(scale * (1.2 + .105 * Math.sin(phase)));
        Vec3 last = root;
        double width = .133;
        double depth = .09;
        int n = f.simple() ? 5 : 12;
        Patch flesh = new Patch(1, 1, 5, 12);
        for (int j = 1; j <= n; j++) {
            double t = (double) j / n;
            Vec3 here = wave(root, reach, wide, high, phase, t * .58, 0);
            double w = .133 + .021 * Math.sin(Math.PI * t) - .046 * t * t;
            double d = .09 - .055 * t;
            segment(b, last, here, wide, high, width, w, depth, d, flesh.slice((j - 1.0) / n, t));
            if (j == 1) ring(b, f, root, reach.normalize().scale(.095 * scale), wide, high);
            if (!f.simple() && j == 7) {
                Vec3 gloss = wide.scale(-w * .56).add(high.scale(d * 1.07));
                b.shaft(last.add(gloss), here.add(gloss), .019 * scale, .009 * scale, 0xffefa3);
            }
            last = here;
            width = w;
            depth = d;
        }
        int steps = f.simple() ? 5 : 10;
        for (int s = -1; s <= 1; s += 2) {
            Patch tip = new Patch(s < 0 ? 8 : 12, 1, 2, 10);
            Vec3 before = last.add(wide.scale(width * .5 * s));
            for (int j = 1; j <= steps; j++) {
                double t = (double) j / steps;
                double prev = (j - 1.0) / steps;
                Vec3 next =
                        wave(root, reach, wide, high, phase, .58 + .42 * t, s)
                                .add(wide.scale(s * (width * .5 + .225 * Math.sin(t * 1.37))));
                segment(
                        b,
                        before,
                        next,
                        wide,
                        high,
                        width * .5 * (1 - prev * prev),
                        width * .5 * (1 - t * t),
                        depth * (1 - prev),
                        depth * (1 - t),
                        tip.slice(prev, t));
                before = next;
            }
        }
    }

    // Two abutting hoops. Overlapping bands flicker when the wand swings close to the eye.
    private static void ring(Facets b, Frame f, Vec3 root, Vec3 along, Vec3 wide, Vec3 high) {
        Vec3 last = root.add(wide.scale(.169));
        Vec3 band = along.scale(.4);
        for (int i = 1; i <= 10; i++) {
            double angle = i * Math.PI / 5;
            Vec3 next =
                    root.add(wide.scale(.169 * Math.cos(angle)))
                            .add(high.scale(.126 * Math.sin(angle)));
            double light = i <= 5 ? 1 : .71;
            b.face(last, next, next.add(band), last.add(band), Facets.shade(f.binding(), light));
            b.face(
                    last.add(band),
                    next.add(band),
                    next.add(along),
                    last.add(along),
                    Facets.shade(f.color(), light));
            b.face(last.add(along), next.add(along), root.add(along), root.add(along), 0x955620);
            last = next;
        }
    }

    private static Vec3 wave(
            Vec3 root, Vec3 reach, Vec3 wide, Vec3 high, double phase, double t, int tip) {
        double spread = Math.max(0, (t - .58) / .42);
        double wave = Math.sin(t * 8.5 - phase + tip * .92 * spread);
        return root.add(reach.scale(t))
                .add(high.scale(t * (.12 + .182 * wave)))
                .add(wide.scale(.099 * t * Math.sin(7 * t - phase + .8)));
    }

    // Bevel the edges. The middle lies in a shallow groove.
    private static void segment(
            Facets b,
            Vec3 a,
            Vec3 z,
            Vec3 wide,
            Vec3 high,
            double wa,
            double wz,
            double da,
            double dz,
            Patch strip) {
        Vec3 topA = a.add(high.scale(.63 * da));
        Vec3 topZ = z.add(high.scale(.63 * dz));
        for (int sign = -1; sign <= 1; sign += 2) {
            Vec3 x = wide.scale(sign);
            Vec3 lipA = a.add(x.scale(.65 * wa)).add(high.scale(da));
            Vec3 lipZ = z.add(x.scale(.65 * wz)).add(high.scale(dz));
            Vec3 edgeA = a.add(x.scale(wa));
            Vec3 edgeZ = z.add(x.scale(wz));
            double u = strip.u() + strip.width() * .5;
            double half = strip.width() * .5 * sign;
            Patch center = new Patch(u, strip.v(), half * .7, strip.height());
            Patch edge = new Patch(u + half * .7, strip.v(), half * .3, strip.height());
            b.face(topA, lipA, lipZ, topZ, 0xffffff, center);
            b.face(lipA, edgeA, edgeZ, lipZ, 0xffe6e1, edge);
            b.face(
                    edgeA,
                    a.subtract(high.scale(da)),
                    z.subtract(high.scale(dz)),
                    edgeZ,
                    0xc99bb3,
                    center);
        }
    }
}
