package io.github.virtuouz.slop.magic.client.paint;

import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.core.client.look.Facets.Patch;
import io.github.virtuouz.slop.core.client.look.Facets.Section;
import io.github.virtuouz.slop.magic.client.SpellPainters.Frame;
import io.github.virtuouz.slop.magic.impl.cast.GroundAim;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Both rows pivot at the corners of the mouth. The tongue curls back before they meet. */
public final class Teeth {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Patch TONGUE = new Patch(1, 9, 12, 16);

    private Teeth() {}

    public static void bite(Facets b, Frame f) {
        f.paint(b, "maw");
        double t = f.age();
        double open = Math.min(1, Math.min(t / 3.6, Math.max(0, (8 - t) / 2.6)));
        double scale = Math.min(1, Math.min((t + .4) / 2.4, f.left() / 3.4));
        Vec3 way = f.shape().way().normalize();
        Vec3 side = Math.abs(way.y) > .99 ? new Vec3(1, 0, 0) : way.cross(UP).normalize();
        Vec3 up = side.cross(way);
        Vec3 base = f.at().subtract(way.scale(.60 + .32 * open));
        for (int sign = -1; sign <= 1; sign += 2) {
            Vec3 cheek = base.add(side.scale(.68 * sign * scale));
            Vec3 corner = cheek.subtract(way.scale(.13 * scale));
            for (int top = -1; top <= 1; top += 2) {
                Vec3 end = cheek.add(up.scale(top * .22 * scale));
                b.shaft(corner, end, .076 * scale, .127 * scale, 0xe59a99, new Patch(5, 1, 3, 5));
                Vec3 tendon =
                        end.add(way.scale(.27 * scale)).add(up.scale(top * .16 * scale * open));
                b.shaft(
                        corner,
                        tendon,
                        .039 * scale,
                        .074 * scale,
                        0xff9e9b,
                        new Patch(9, 1, 2, 5));
            }
            b.shaft(
                    corner.subtract(way.scale(.09 * scale)),
                    corner,
                    .046 * scale,
                    .074 * scale,
                    f.binding());
        }
        for (int sign = -1; sign <= 1; sign += 2) {
            double angle = open * (sign < 0 ? .75 : .5);
            Vec3 along = way.scale(Math.cos(angle)).add(up.scale(sign * Math.sin(angle)));
            Vec3 out = up.scale(sign * Math.cos(angle)).subtract(way.scale(Math.sin(angle)));
            Vec3 hinge = base.add(up.scale(sign * .245 * scale));
            jaw(b, f, hinge, along.scale(scale), out.scale(scale), side.scale(scale), scale, sign);
            if (sign < 0)
                tongue(b, hinge, along.scale(scale), out.scale(-scale), side.scale(scale), open);
        }
    }

    private static void jaw(
            Facets b,
            Frame f,
            Vec3 hinge,
            Vec3 along,
            Vec3 out,
            Vec3 side,
            double scale,
            int sign) {
        Section last = null;
        for (int i = 0; i <= 12; i++) {
            double a = (i - 6) * Math.PI / 12;
            Vec3 normal = side.scale(Math.sin(a)).add(along.scale(Math.cos(a)));
            Vec3 gum =
                    hinge.add(side.scale(.69 * Math.sin(a))).add(along.scale(1.02 * Math.cos(a)));
            Section next =
                    new Section(gum, normal.scale(.145), out.scale(.135 + .025 * Math.cos(a)));
            Patch tissue = new Patch(1 + 4 * (i % 6), 1, 4, 6);
            if (last == null) b.cap(next, 0x9f3444, tissue);
            else b.join(last, next, 0xffffff, tissue);
            if (i == 12) b.cap(next, 0x9f3444, tissue);
            last = next;
            if (i == 0 || i == 12) {
                Vec3 end = gum.add(out.scale(.12));
                b.shaft(end, end.add(out.scale(.085)), .122 * scale, .098 * scale, f.binding());
                b.shaft(
                        end.add(out.scale(.085)),
                        end.add(out.scale(.13)),
                        .066 * scale,
                        .06 * scale,
                        f.color());
                continue;
            }
            boolean canine = i == 3 || i == 9;
            Vec3 root = gum.subtract(out.scale(.095)).add(normal.scale(sign * .043));
            double length = (canine ? .54 : .35 + .044 * Math.cos(5 * i)) * (sign < 0 ? .82 : 1);
            Vec3 tip = root.subtract(out.scale(length)).subtract(normal.scale(.11));
            tooth(b, root, tip, normal.scale(.06), .09 * scale, i, 0xffffff);
            if (!f.simple() && sign > 0 && (i == 4 || i == 8)) {
                b.shaft(tip, tip.add(0, -.12 * scale, 0), .014 * scale, .004, 0xffab90);
            }
        }
    }

    private static void tongue(Facets b, Vec3 hinge, Vec3 along, Vec3 up, Vec3 side, double open) {
        Section last = null;
        for (int i = 0; i <= 8; i++) {
            double t = i / 8.0;
            double lift = .08 + .18 * Math.sin(t * 4.8) * open + .35 * t * t * open;
            Vec3 at = hinge.add(along.scale(t * (.55 + .34 * open))).add(up.scale(lift));
            Section next =
                    new Section(
                            at,
                            side.scale(.36 - .22 * Math.pow(t, 4)),
                            up.scale(.095 - .06 * t * t));
            if (last != null) b.join(last, next, 0xffffff, TONGUE.slice(t - .125, t));
            else b.cap(next, 0xd79da0, TONGUE.slice(0, .25));
            last = next;
        }
        b.cap(last, 0xffffff, TONGUE.slice(.86, 1));
    }

    private static void tooth(
            Facets b, Vec3 root, Vec3 tip, Vec3 bend, double size, int index, int tint) {
        Patch strip = new Patch(15 + index % 3 * 4, 9, 4, 12);
        Vec3 shoulder = root.lerp(tip, .4).add(bend.scale(.5));
        b.shaft(root, shoulder, size * .82, size, tint, strip.slice(0, .43));
        b.shaft(shoulder, tip, size, .006, tint, strip.slice(.43, 1));
    }

    public static void rain(Facets b, Frame f) {
        f.paint(b, "maw");
        ManyHands.ring(b, f);
        // Each tooth keeps its own column, angle and landing time across redraws.
        int count = f.simple() ? 18 : 48;
        for (int i = 0; i < count; i++) {
            double time = f.age() + 10 - f.shape().hits() - i * 27.0 / count;
            if (time < 0) continue;
            int cycle = (int) (time / 27);
            double age = time % 27;
            double size = Math.min(1, Math.min((27 - age) / 9, f.left() / 6));
            double angle = i * 2.39996 + cycle * 1.23;
            double r = Math.sqrt((i + .5) / count) * f.shape().width();
            Vec3 spoke = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 foot = GroundAim.near(f.camera().getEntity(), f.at().add(spoke.scale(r)), 1.8);
            if (f.world()
                            .getHeight(
                                    Heightmap.Types.MOTION_BLOCKING,
                                    (int) Math.floor(foot.x),
                                    (int) Math.floor(foot.z))
                    > Math.ceil(foot.y)) continue;
            double fall = 7 * Math.max(0, 1 - age * age / 100);
            if (fall == 0) {
                Vec3 mark = foot.add(0, .017, 0);
                b.shaft(mark, mark.add(0, .012, 0), .105 * size, .065 * size, 0x4b2433);
                if (!f.simple() && age < 15) {
                    Vec3 chip =
                            mark.add(spoke.scale((age - 10) * .074))
                                    .add(0, .13 * Math.sin((age - 10) * .62), 0);
                    b.shaft(chip, chip.add(spoke.scale(.07)), .038, 0, 0xb89d7e);
                }
            }
            Vec3 tip = foot.add(0, fall - .11, 0);
            Vec3 root =
                    tip.add(0, size * (.54 + .13 * Math.sin(i * 4)), 0)
                            .add(spoke.scale(size * (.14 + .08 * Math.sin(i * 37))));
            tooth(
                    b,
                    root,
                    tip,
                    spoke.scale(-.105 * size),
                    .1 * size,
                    i,
                    Facets.shade(0xffffff, .56 + .44 * size));
            if (!f.simple()) {
                for (int sign = -1; sign <= 1; sign += 2) {
                    Vec3 end = root.add(spoke.scale(sign * .08 * size)).add(0, .135 * size, 0);
                    b.shaft(root, end, .05 * size, .012, 0xb67056);
                }
                if (fall > 0 && !f.quiet()) b.shaft(root, root.add(0, .57, 0), .032, 0, 0xffedbe);
            }
        }
    }
}
