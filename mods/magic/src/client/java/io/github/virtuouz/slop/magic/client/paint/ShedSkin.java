package io.github.virtuouz.slop.magic.client.paint;

import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.core.client.look.Facets.Patch;
import io.github.virtuouz.slop.magic.client.SpellPainters.Frame;
import net.minecraft.world.phys.Vec3;

/** A hollow mask and an unfastened hide. Every panel is one sheet, open on the inside. */
public final class ShedSkin {
    private static final int LIGHT = 0xffffff;
    private static final int SHADE = 0xb29aaa;
    private static final int FOLD = 0xd2bcba;
    private static final Patch MASK = new Patch(1, 1, 8, 8);
    private static final Patch FRONT = new Patch(1, 11, 10, 14);
    private static final Patch BACK = new Patch(13, 11, 5, 14);
    private static final Patch SLEEVE = new Patch(20, 11, 4, 14);
    private static final Patch HEM = new Patch(1, 27, 10, 11);
    private static final Patch GUSSET = new Patch(11, 1, 4, 8);

    private final Facets brush;
    private final Frame frame;
    private final Vec3 front;
    private final Vec3 side;
    private final double cave;
    private final double sag;
    private final double sway;
    private final double tilt;

    private ShedSkin(Facets b, Frame f) {
        brush = b;
        frame = f;
        front = f.shape().way().multiply(1, 0, 1);
        side = new Vec3(-front.z, 0, front.x);
        cave = Math.clamp(1 - f.left() / 11, 0, 1);
        sag = Math.clamp((f.age() - 8) / 22, 0, 1);
        sway = f.quiet() ? 0 : .025 * Math.sin(f.age() * .22);
        tilt = f.shape().way().y * (1 - sag) * .76 - .36 * sag;
    }

    public static void draw(Facets b, Frame f) {
        if (b.eye().subtract(f.at()).horizontalDistance() < .9) return;
        f.paint(b, "hide");
        ShedSkin hide = new ShedSkin(b, f);
        hide.mask();
        hide.panel(FRONT, 1.40, .59, .31, .26, .135);
        hide.panel(HEM, .78, .03, .25, .34, .09);
        hide.flap(-1);
        hide.flap(1);
    }

    // The crest comes down first. The lower folds buckle in alternating directions.
    private Vec3 at(double x, double y, double z) {
        double drop = Math.clamp(cave * 1.55 - .29 * (1.85 - y), 0, 1);
        double bend = Math.max(0, y - 1.24);
        double height = Math.clamp(frame.shape().height() / 1.8, .74, 1.1);
        return frame.at()
                .add(side.scale(x * (1 - .42 * drop) + sway * y - sag * bend * .12))
                .add(0, (y * height - .18 * sag * bend) * (1 - .96 * drop) + drop * .064, 0)
                .add(front.scale(z + sag * bend * .27 + drop * Math.sin(y * 8) * .25));
    }

    private Vec3 maskAt(double x, double t, double depth) {
        double y = (.5 - t) * .49;
        return at(
                x,
                1.625 + y * Math.cos(tilt) + depth * Math.sin(tilt),
                .045 + depth * Math.cos(tilt) - y * Math.sin(tilt));
    }

    private void mask() {
        // There is no back to the mask. The holes are cut out of the sheet itself.
        for (int s = -1; s <= 1; s += 2) {
            Vec3 top = maskAt(.23 * s, 0, .116);
            Vec3 low = maskAt(.193 * s, 1, .128);
            Vec3 rim = maskAt(.173 * s, .04, -.133);
            Vec3 torn = maskAt(.208 * s, .93, -.079);
            Patch half = new Patch(5, 1, 4 * s, 8);
            brush.face(maskAt(0, 0, .184), top, low, maskAt(0, 1, .227), LIGHT, half);
            brush.face(top, rim, torn, low, SHADE, GUSSET);
            brush.face(
                    low, torn, at(.135 * s, 1.28, -.097), at(.192 * s, 1.3, .125), SHADE, GUSSET);
            brush.shaft(low, maskAt(.14 * s, .68, .163), .012, .01, frame.color());
            brush.face(maskAt(0, 0, .184), top, rim, maskAt(0, .04, -.127), LIGHT, GUSSET);
            brush.shaft(rim, torn, .015, .011, frame.color());
            if (!frame.simple()) {
                for (int j = 0; j < 3; j++) {
                    Vec3 stitch = rim.lerp(torn, .22 + j * .24);
                    brush.shaft(
                            stitch,
                            stitch.add(side.scale(-s * .057)).add(0, -.033, 0),
                            .016,
                            .009,
                            frame.binding());
                }
            }
        }
    }

    private void panel(Patch patch, double top, double bottom, double a, double b, double z) {
        // Pleats keep the shadow in the recess while the hem moves.
        int folds = frame.simple() ? 4 : 6;
        for (int j = 0; j < 3; j++) {
            double t = j / 3.0;
            double next = (j + 1) / 3.0;
            for (int i = 0; i < folds; i++) {
                double u = (double) i / folds;
                Patch strip =
                        new Patch(
                                patch.u() + patch.width() * u,
                                patch.v(),
                                patch.width() / folds,
                                patch.height());
                brush.face(
                        pleat(i, folds, t, top, bottom, a, b, z),
                        pleat(i + 1, folds, t, top, bottom, a, b, z),
                        pleat(i + 1, folds, next, top, bottom, a, b, z),
                        pleat(i, folds, next, top, bottom, a, b, z),
                        i % 2 == 0 ? LIGHT : FOLD,
                        strip.slice(t, next));
            }
        }
    }

    private Vec3 pleat(
            int i, int count, double t, double top, double bottom, double a, double b, double z) {
        double x = (2.0 * i / count - 1) * (a + (b - a) * t);
        double y = top + (bottom - top) * t;
        double depth = z + (.026 + .027 * t) * (i % 2 == 0 ? -1 : 1) + .034 * Math.sin(11 * y);
        return at(x, y, depth);
    }

    private void flap(int s) {
        Vec3 shoulder = at(.314 * s, 1.4, .12);
        Vec3 shoulderBack = at(.33 * s, 1.38, -.148);
        Vec3 seam = at(.082 * s, 1.38, -.174);
        Vec3 waist = at(.283 * s, .89, -.127);
        Vec3 split = at(.19 * s, .96, -.217);
        Vec3 tail = at(.324 * s, .45, -.16);
        Vec3 corner = at(.106 * s, .54, -.225);
        brush.face(shoulder, shoulderBack, seam, at(0, 1.4, .12), LIGHT, GUSSET);
        brush.face(shoulder, shoulderBack, waist, at(.26 * s, .86, .11), SHADE, GUSSET);
        brush.face(shoulderBack, seam, split, waist, LIGHT, BACK.slice(0, .5));
        brush.face(waist, split, corner, tail, FOLD, BACK.slice(.5, 1));
        brush.shaft(seam, split, .026, .019, frame.color());
        brush.shaft(split, corner, .018, .006, frame.color());
        for (int j = 0; j < 3; j++) {
            Vec3 knot = seam.lerp(split, .1 + .29 * j);
            brush.shaft(
                    knot,
                    knot.add(side.scale(-s * (.087 - .015 * j))).add(0, -.043 - j * .021, -.003),
                    .019,
                    .009,
                    frame.binding());
        }
        // A split sleeve, still extended at release, empty and limp a moment later.
        double stretch = (1 - sag) * (s == 1 ? .27 : .115);
        Vec3 elbow = at(.435 * s, 1.068, stretch * .34 - .065);
        Vec3 cuff = at(s * (.467 + sway), .601 + stretch * .52, .1 + stretch);
        Vec3 edge = side.scale(s * .117);
        Vec3 inner = elbow.subtract(edge);
        Vec3 outer = elbow.add(edge);
        Vec3 a = cuff.subtract(edge.scale(.75));
        Vec3 b = cuff.add(edge.scale(.88));
        brush.face(shoulder, at(.516 * s, 1.328, .056), outer, inner, LIGHT, SLEEVE.slice(0, .46));
        brush.face(inner, outer, b, a, FOLD, SLEEVE.slice(.46, 1));
        Vec3 ridge = outer.subtract(front.scale(.115));
        brush.face(at(.516 * s, 1.328, .056), shoulderBack, ridge, outer, SHADE, GUSSET);
        brush.face(outer, ridge, b.subtract(front.scale(.086)), b, LIGHT, SLEEVE.slice(.46, 1));
        brush.shaft(inner.lerp(a, .55), outer.lerp(b, .55), .028, .032, frame.color());
        brush.shaft(inner.lerp(a, .65), outer.lerp(b, .65), .019, .018, frame.binding());
        if (!frame.simple()) {
            for (int j = 0; j < 3; j++) {
                Vec3 from = at(s * (.26 + .014 * j), 1.18 - j * .128, .156);
                brush.shaft(
                        from,
                        at(s * (.196 + .017 * j), 1.228 - j * .128, .128),
                        .017,
                        .013,
                        frame.binding());
            }
        }
    }
}
