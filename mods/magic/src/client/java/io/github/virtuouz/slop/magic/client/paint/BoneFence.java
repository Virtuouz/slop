package io.github.virtuouz.slop.magic.client.paint;

import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.core.client.look.Facets.Patch;
import io.github.virtuouz.slop.core.client.look.Facets.Section;
import io.github.virtuouz.slop.magic.client.SpellPainters.Frame;
import io.github.virtuouz.slop.magic.impl.cast.GroundAim;
import net.minecraft.world.phys.Vec3;

/** Paired ribs with broad, buried joints. A fracture zigzags across both faces of the bone. */
public final class BoneFence {
    private static final double[] UP = {-.06, .06, .13, .24, .41, .60, .76, .89, .97, 1};
    private static final double[] BEND = {0, .05, .11, .22, .31, .28, .15, -.04, -.25, -.41};
    private static final double[] WIDTH = {.15, .23, .14, .12, .135, .125, .109, .084, .054, 0};
    // Length along the curve, in pixels. The shorter outer ribs show less of the grain.
    private static final int[] ROW = {0, 6, 10, 15, 23, 32, 40, 47, 51, 53};

    private BoneFence() {}

    public static void draw(Facets b, Frame f) {
        f.paint(b, "old_bone");
        double width = f.shape().width();
        int ribs = Math.clamp((int) Math.round(width) + 1, 2, 24);
        Vec3 ahead = f.shape().way();
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
        for (int i = 0; i < ribs; i++) {
            double offset = width * (i / (ribs - 1.0) - .5);
            Vec3 foot = GroundAim.near(f.camera().getEntity(), f.at().add(side.scale(offset)), 2);
            double near = foot.subtract(b.eye()).horizontalDistance();
            if (near < .84) continue;
            double edge = Math.abs(offset) * 2 / width;
            double rise = Math.clamp((f.age() - edge * 3) / 7, 0, 1);
            double fall = Math.min(1, f.left() / 5);
            double height =
                    f.shape().height() * (1 - .19 * edge) * (1 - Math.pow(1 - rise, 3)) * fall;
            if (height < .02) continue;
            int cracks = (f.shape().hits() + i) / ribs;
            rib(
                    b,
                    f,
                    foot,
                    ahead,
                    side.scale(offset > 0 ? 1 : -1),
                    height,
                    cracks,
                    i,
                    1 - .19 * edge);
        }
    }

    private static void rib(
            Facets b,
            Frame f,
            Vec3 foot,
            Vec3 normal,
            Vec3 out,
            double height,
            int cracks,
            int index,
            double length) {
        Section last = null;
        for (int j = 0; j < UP.length; j++) {
            Vec3 center = foot.add(out.scale(BEND[j] * height / 3)).add(0, UP[j] * height, 0);
            double w = WIDTH[j];
            Section next = new Section(center, out.scale(w), normal.scale(.82 * w));
            if (last != null) {
                int pixels = Math.clamp((int) Math.round(16 * (WIDTH[j - 1] + w)), 1, 5);
                double u = 1 + 5 * (index % 6) + (5 - pixels) / 2;
                double row = Math.round(ROW[j - 1] * length);
                Patch strip = new Patch(u, 2 + row, pixels, Math.round(ROW[j] * length) - row);
                b.join(last, next, 0xffffff, strip);
                if (!f.simple() && (j == 5 || j == 8)) {
                    b.shaft(last.b(), next.b(), .012, 0, 0xffefc6);
                    b.shaft(last.c(), next.c(), .012, 0, 0xffefc6);
                }
                if (j == 2 && !f.simple()) {
                    for (int sign = -1; sign <= 1; sign += 2) {
                        Vec3 spur = center.add(normal.scale(sign * .13));
                        b.shaft(
                                spur,
                                spur.add(0, -.13, 0).add(normal.scale(sign * .19)),
                                .086,
                                .015,
                                0xffffff,
                                new Patch(1 + 5 * (index % 6), 12, 2, 4));
                    }
                }
                if (j == 3) {
                    Section cuff = new Section(center, out.scale(.144), normal.scale(.117));
                    b.join(
                            new Section(center.add(0, -.14, 0), out.scale(.17), normal.scale(.137)),
                            cuff,
                            f.color(),
                            new Patch(1, 60, 5, 2));
                    b.join(
                            cuff,
                            new Section(center.add(0, .10, 0), out.scale(.141), normal.scale(.115)),
                            f.binding(),
                            new Patch(1, 61, 5, 1));
                }
                if ((j == 4 + index % 3 && cracks > 0) || (j == 7 && cracks > 1)) {
                    crack(b, f, last.a(), last.b(), next.a(), next.b());
                    crack(b, f, last.d(), last.c(), next.d(), next.c());
                }
            }
            last = next;
        }
    }

    private static void crack(Facets b, Frame f, Vec3 a, Vec3 btm, Vec3 c, Vec3 d) {
        Vec3 left = a.lerp(c, .54);
        Vec3 right = btm.lerp(d, .69);
        Vec3 high = a.lerp(c, .81).lerp(btm.lerp(d, .81), .55);
        Vec3 low = a.lerp(c, .29).lerp(btm.lerp(d, .29), .37);
        double w = .022 + .018 * (1 - f.shape().health());
        b.shaft(left, high, w, w, 0x341838);
        b.shaft(high, low, w, w, 0x341838);
        b.shaft(low, right, w, w, 0x341838);
        b.shaft(low, low.lerp(a, .87), w, .002, 0x341838);
        b.shaft(high, high.lerp(d, .9), w, .006, f.color());
        Vec3 middle = high.lerp(low, .51);
        b.shaft(middle, middle.add(0, .043, 0), w * 1.16, w * 1.1, f.color());
    }
}
