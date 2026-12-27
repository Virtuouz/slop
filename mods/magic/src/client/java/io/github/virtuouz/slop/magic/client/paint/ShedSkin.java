package io.github.virtuouz.slop.magic.client.paint;

import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.core.client.look.Facets.Section;
import io.github.virtuouz.slop.magic.client.SpellPainters.Frame;
import net.minecraft.world.phys.Vec3;

/** A split hide. The crown falls first and the lower folds spill out around the feet. */
public final class ShedSkin {
    private static final int HIDE = 0xb78062;
    private static final int WAX = 0xf2cc99;
    private static final int INSIDE = 0x31172a;
    private static final int CREASE = 0x774046;

    private final Facets brush;
    private final Frame frame;
    private final Vec3 front;
    private final Vec3 side;
    private final double cave;
    private final double sag;

    private ShedSkin(Facets b, Frame f) {
        brush = b;
        frame = f;
        front = f.shape().way();
        side = new Vec3(-front.z, 0, front.x);
        cave = Math.max(0, 1 - f.left() / 9);
        sag = f.quiet() ? 0 : Math.sin(f.age() * .19) * .035;
    }

    public static void draw(Facets b, Frame f) {
        if (b.eye().subtract(f.at()).horizontalDistance() < .9) return;
        ShedSkin hide = new ShedSkin(b, f);
        hide.half(-1);
        hide.half(1);
    }

    private Vec3 at(double x, double y, double z) {
        double fold = Math.clamp(cave * 1.45 - .25 * (1.8 - y), 0, .94);
        double bend = Math.max(0, y - 1.3);
        return frame.at()
                .add(side.scale(x * (1 + .55 * fold) + sag * y))
                .add(0, y * (1 - fold) - .26 * bend, 0)
                .add(front.scale(z + .40 * bend + fold * Math.sin(y * 7) * .19));
    }

    private void strip(
            double x,
            double bottom,
            double top,
            double depth,
            double width,
            double high,
            int color) {
        brush.shaft(at(x, bottom, depth), at(x, top, depth), width, high, color);
    }

    private void half(int s) {
        // The open legs, with a turned hem and a sinew down the shin.
        Vec3 foot = at(.154 * s, .025, .02);
        Vec3 knee = at(.147 * s, .39, .078);
        Vec3 hip = at(.123 * s, .8, -.02);
        brush.shaft(foot, knee, .105, .084, HIDE);
        brush.shaft(knee, hip, .105, .134, 0xb17b62);
        brush.shaft(foot, foot.add(0, .073, 0), .118, .108, CREASE);
        if (!frame.simple())
            brush.shaft(foot.add(front.scale(.104)), knee.add(front.scale(.087)), .013, .019, WAX);

        Section waist = new Section(hip, side.scale(.126), front.scale(.13));
        Section chest = new Section(at(.192 * s, 1.21, 0), side.scale(.098), front.scale(.152));
        Section shoulder = new Section(at(.164 * s, 1.43, 0), side.scale(.171), front.scale(.117));
        brush.join(waist, chest, HIDE);
        brush.join(chest, shoulder, 0xd7aa7c);
        brush.cap(shoulder, WAX);
        brush.shaft(at(.234 * s, .83, .103), at(.28 * s, 1.29, .127), .016, .037, CREASE);
        for (int face = -1; face <= 1; face += 2) {
            Vec3 low = at(0, .79, face * .13);
            Vec3 split = at(.094 * s, 1.21, face * .15);
            Vec3 high = at(0, 1.43, face * .12);
            brush.shaft(low, split, .022, .028, frame.color());
            brush.shaft(split, high, .028, .022, frame.color());
            if (!frame.simple()) {
                for (int i = 0; i < 4; i++) {
                    double y = .9 + .112 * i;
                    brush.shaft(
                            at(.13 * s, y, face * .146),
                            at(-.008 * s, y + .055, face * .163),
                            .016,
                            .011,
                            frame.binding());
                }
            }
        }

        Vec3 elbow = at(s * (.397 + sag), 1.04, -.055);
        Vec3 hand = at(s * (.414 - sag), .67, .064);
        brush.shaft(at(.31 * s, 1.358, 0), elbow, .114, .079, HIDE);
        brush.shaft(elbow, hand, .092, .069, 0xab745d);
        brush.shaft(hand, hand.add(0, .095, 0), .075, .076, frame.color());
        brush.shaft(hand.add(0, .096, 0), hand.add(0, .145, 0), .079, .077, frame.binding());
        for (int j = -1; j <= 1; j++) {
            Vec3 finger = hand.add(side.scale(.05 * j));
            brush.shaft(
                    finger,
                    finger.add(0, -.145 + .029 * Math.abs(j), 0).add(front.scale(.066)),
                    .026,
                    .009,
                    WAX);
        }

        // A drooping mask, cut away around the eyes and mouth.
        strip(.11 * s, 1.46, 1.79, .005, .103, .114, HIDE);
        strip(.11 * s, 1.75, 1.84, .01, .12, .09, WAX);
        strip(.094 * s, 1.55, 1.73, .134, .104, .117, INSIDE);
        strip(.112 * s, 1.689, 1.79, .186, .116, .109, WAX);
        strip(.166 * s, 1.54, 1.69, .177, .048, .051, HIDE);
        strip(.02 * s, 1.578, 1.703, .215, .033, .038, 0xe3b788);
        strip(.093 * s, 1.526, 1.567, .207, .051, .067, HIDE);
        strip(.128 * s, 1.51, 1.613, .227, .015, .012, frame.color());
        strip(.066 * s, 1.49, 1.802, -.113, .031, .068, INSIDE);
        strip(.098 * s, 1.48, 1.818, -.142, .023, .022, frame.color());
        strip(.142 * s, 1.43, 1.83, -.109, .035, .015, WAX);
        if (!frame.simple()) {
            for (int i = 0; i < 3; i++) {
                double y = 1.52 + i * .089;
                brush.shaft(
                        at(.137 * s, y, -.149),
                        at(.051 * s, y + .032, -.167),
                        .012,
                        .009,
                        frame.binding());
            }
        }
    }
}
