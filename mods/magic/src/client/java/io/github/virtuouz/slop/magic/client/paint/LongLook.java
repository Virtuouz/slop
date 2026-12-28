package io.github.virtuouz.slop.magic.client.paint;

import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.core.client.look.Facets.Patch;
import io.github.virtuouz.slop.magic.client.SpellPainters.Frame;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The lids stretch as the eye heats. Its slit contracts around the line of light. */
public final class LongLook {
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private LongLook() {}

    public static void draw(Facets b, Frame f) {
        if (!(f.target() instanceof LivingEntity caster)) return;
        f.paint(b, "eye");
        Vec3 aim = caster.getViewVector(f.partial());
        Vec3 right = aim.cross(UP).normalize();
        if (right.lengthSqr() < .01) right = new Vec3(1, 0, 0);
        Vec3 high = right.cross(aim);
        int hand = caster.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        Vec3 from = caster.getEyePosition(f.partial());
        Vec3 center =
                from.add(aim.scale(f.firstPerson() ? 1.18 : .94))
                        .add(right.scale(hand * (f.firstPerson() ? .98 : .42)))
                        .subtract(high.scale(f.firstPerson() ? -.16 : .11));
        double heat = f.shape().health();
        double swell = Math.min(1, Math.min((f.age() + 1) / 5, f.left() / 4));
        double size = (f.firstPerson() ? .53 : .88) * (.83 + .17 * heat) * swell;
        double opening = .46 + .54 * heat;
        Vec3 z = b.eye().subtract(center).normalize();
        Vec3 x = UP.cross(z).normalize();
        if (x.lengthSqr() < .01) x = right;
        Vec3 y = z.cross(x);
        x = x.scale(size);
        y = y.scale(size);
        z = z.scale(size);
        Vec3 end = from.add(f.shape().way());
        double width = (.006 + .008 * heat) * swell;
        if (f.shape().way().lengthSqr() > .02) {
            b.shaft(center, end, width, width * .53, Facets.shade(0xffdf4a, .66 + .34 * heat));
            if (!f.simple() && heat > .02) {
                for (int i = 0; i < 5; i++) {
                    Vec3 point =
                            end.lerp(center, .04)
                                    .add(right.scale(Math.sin(i * 5 + f.age() * .44) * .11))
                                    .add(high.scale(Math.cos(i * 4 + f.age() * .39) * .16));
                    b.shaft(point, point.add(high.scale(.09)), .021 * heat, 0, 0xffed84);
                }
            }
        }

        // A convex almond between two fleshy rims.
        Vec3 lastTop = null, lastBottom = null, lastMid = null;
        for (int i = 0; i <= 12; i++) {
            double u = (i - 6) / 6.0;
            double round = Math.sqrt(1 - u * u);
            Vec3 middle = center.add(x.scale(u * .39)).add(z.scale(.19 * round));
            Vec3 edge = center.add(x.scale(u * .39)).add(z.scale(.11 * round));
            Vec3 top = edge.add(y.scale(.287 * round * opening));
            Vec3 bottom = edge.subtract(y.scale(.259 * round * opening));
            if (i > 0) {
                b.face(lastTop, top, middle, lastMid, 0xffffff, new Patch(i, 1, 1, 4));
                b.face(lastMid, middle, bottom, lastBottom, 0xfff5e5, new Patch(i, 5, 1, 4));
                Patch lid = new Patch(14 + i, 1, 1, 4);
                b.shaft(lastTop, top, .045 * size, .044 * size, 0xffede6, lid);
                b.shaft(lastBottom, bottom, .033 * size, .033 * size, 0xe7ccd3, lid);
                if (!f.simple() && i % 3 == 1)
                    b.shaft(
                            top,
                            top.add(y.scale(.104)).subtract(z.scale(.055)),
                            .035 * size,
                            0,
                            0x441729);
            }
            lastTop = top;
            lastBottom = bottom;
            lastMid = middle;
        }
        double pulse = f.quiet() ? 0 : Math.sin(f.age() * .31) * .012;
        Vec3 iris = center.add(z.scale(.2)).add(x.scale(pulse));
        disc(b, iris, x, y, .163, .186 * opening, 0x47152a);
        iris = iris.add(z.scale(.009));
        disc(b, iris, x, y, .145, .173 * opening, 0xff861c);
        iris = iris.add(z.scale(.009));
        disc(b, iris, x, y, .103, .145 * opening, 0xffe44a);
        iris = iris.add(z.scale(.009));
        disc(b, iris, x, y, .054 - .035 * heat, .137 * opening, 0x16091b);
        // The wet highlights move across the cornea, independent of the slit.
        Vec3 glint =
                iris.add(y.scale(.063 * opening))
                        .subtract(x.scale(.061 + pulse))
                        .add(z.scale(.013));
        disc(b, glint, x, y, .026, .025 * opening, 0xffffff);
        disc(
                b,
                glint.add(x.scale(.144)).subtract(y.scale(.117 * opening)),
                x,
                y,
                .013,
                .013 * opening,
                0xfffee3);
        for (int i = -1; i <= 1; i++) {
            Vec3 root =
                    center.add(x.scale(i * .18))
                            .subtract(y.scale((i == 0 ? .225 : .195) * opening));
            double phase = i * 7.7 + f.age() * (f.quiet() ? .04 : .22);
            Vec3 tip = root.subtract(y.scale(.27 + .08 * Math.cos(phase))).add(x.scale(i * .045));
            if (!f.simple()) {
                Vec3 bead = root.lerp(tip, .8);
                b.shaft(bead, tip, .026 * size, .013 * size, 0xff887a);
            }
            b.shaft(tip, root, .016 * size, .065 * size, 0xffffff, new Patch(15, 7, 3, 8));
            if (i == 0) b.shaft(tip, tip.lerp(root, .26), .047 * size, .035 * size, f.binding());
        }
    }

    private static void disc(
            Facets b, Vec3 center, Vec3 x, Vec3 y, double width, double height, int color) {
        Vec3 last = center.add(x.scale(width));
        for (int i = 1; i <= 12; i++) {
            double a = i * Math.PI / 6;
            Vec3 next = center.add(x.scale(width * Math.cos(a))).add(y.scale(height * Math.sin(a)));
            b.face(last, next, center, center, Facets.shade(color, i % 2 == 0 ? .89 : 1));
            last = next;
        }
    }
}
