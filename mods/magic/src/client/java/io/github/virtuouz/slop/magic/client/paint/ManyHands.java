package io.github.virtuouz.slop.magic.client.paint;

import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.core.client.look.Facets.Patch;
import io.github.virtuouz.slop.core.client.look.Facets.Section;
import io.github.virtuouz.slop.magic.client.SpellPainters.Frame;
import io.github.virtuouz.slop.magic.impl.cast.GroundAim;
import net.minecraft.world.phys.Vec3;

/** Splayed at the edge of the warning, closed around each captive. */
public final class ManyHands {
    private static final Patch WRIST = new Patch(1, 1, 4, 7);
    private static final Patch PALM = new Patch(7, 1, 6, 5);
    private static final Patch BACK = new Patch(14, 1, 6, 5);
    private static final Patch THUMB = new Patch(11, 10, 3, 7);
    private static final int JOINT = 0xe3d4ca;

    private ManyHands() {}

    public static void ring(Facets b, Frame f) {
        int count = f.simple() ? 24 : 48;
        double arc = Math.toRadians(f.shape().height());
        Vec3 base = f.shape().way().scale(f.shape().width());
        Vec3 last = null;
        for (int i = 0; i <= count; i++) {
            Vec3 edge = f.at().add(base.yRot((float) (arc * (i / (double) count - .5))));
            Vec3 next = GroundAim.near(f.camera().getEntity(), edge, 1.5).add(0, .06, 0);
            if (last != null) b.shaft(last, next, .032, .032, i % 6 == 1 ? f.binding() : f.color());
            last = next;
        }
    }

    public static void summon(Facets b, Frame f) {
        f.paint(b, "hands");
        ring(b, f);
        int count = f.simple() ? 3 : 6;
        for (int i = 0; i < count; i++) {
            Vec3 out = f.shape().way().yRot((float) (Math.PI * 2 * i / count));
            Vec3 root =
                    GroundAim.near(
                            f.camera().getEntity(),
                            f.at().add(out.scale(f.shape().width() * .94)),
                            1.5);
            double rise = Math.clamp(f.age() / 6, 0, 1) * Math.min(1, f.left() / 3);
            hand(b, f, root, out, 1 - 2 * (i % 2), rise, 0);
        }
    }

    public static void grip(Facets b, Frame f) {
        f.paint(b, "hands");
        int count = f.simple() ? 2 : 3;
        for (int i = 0; i < count; i++) {
            Vec3 out =
                    new Vec3(
                            Math.cos(i * Math.PI * 2 / count + .26),
                            0,
                            Math.sin(i * Math.PI * 2 / count + .26));
            Vec3 root = f.at().add(out.scale(f.shape().width() * .5 + .285));
            double rise = Math.clamp((f.age() - i * .55) / 4, 0, 1) * Math.min(1, f.left() / 4);
            double curl = Math.clamp((f.age() - 4 - i * .4) / 5, 0, 1);
            hand(b, f, root, out, 1 - 2 * (i % 2), rise, curl);
        }
    }

    private static void hand(
            Facets b, Frame f, Vec3 root, Vec3 out, int sign, double rise, double curl) {
        if (rise <= 0 || b.eye().distanceToSqr(root) < .7) return;
        Vec3 side = new Vec3(-out.z * sign, 0, out.x * sign);
        double sway = f.quiet() ? 0 : .028 * Math.sin(f.age() * .41 + sign);
        Vec3 wrist = root.add(out.scale(.08 - .13 * curl)).add(0, .33 * rise + sway, 0);
        Vec3 palm = wrist.add(0, .24 * rise, 0).subtract(out.scale(.07 * curl));
        b.shaft(root.add(0, -.1, 0), wrist, .143, .092, 0xe1dae6, WRIST);
        b.shaft(
                wrist.add(0, -.13, 0),
                wrist.add(0, -.052, 0),
                .144,
                .132,
                f.color(),
                new Patch(1, 60, 5, 2));
        b.shaft(wrist.add(0, -.05, 0), wrist, .127, .122, f.binding(), new Patch(1, 61, 5, 1));
        Section bottom = new Section(wrist, side.scale(.113), out.scale(.08));
        Section top = new Section(palm, side.scale(.212), out.scale(.067));
        b.face(bottom.a(), bottom.b(), top.b(), top.a(), 0xffffff, PALM);
        b.face(bottom.c(), bottom.d(), top.d(), top.c(), 0xf4efff, BACK);
        b.face(bottom.a(), bottom.d(), top.d(), top.a(), 0xaaa5b9, WRIST);
        b.face(bottom.b(), bottom.c(), top.c(), top.b(), 0xd0c3c0, WRIST);
        b.cap(top, 0xffffff, new Patch(7, 4, 6, 2));
        for (int i = 0; i < 4; i++) {
            double offset = (i - 1.5) * .108;
            double length = (.41 - .058 * Math.abs(i - 2)) * rise;
            Vec3 base = palm.add(side.scale(offset));
            Vec3 joint =
                    base.add(side.scale(offset * (.55 - .35 * curl)))
                            .add(0, length * (.66 - .17 * curl), 0)
                            .subtract(out.scale(.128 * curl));
            Vec3 tip =
                    joint.add(side.scale(offset * .18))
                            .add(0, length * (.34 - .62 * curl), 0)
                            .subtract(out.scale(.055 + .103 * curl));
            b.shaft(base, joint, .046, .039, 0xf6efff, new Patch(1 + i * 2, 10, 2, 4));
            b.shaft(joint, tip, .043, .031, 0xffffff, new Patch(1 + i * 2, 14, 2, 3));
            if (!f.simple()) b.shaft(joint.lerp(base, .17), joint, .039, .043, 0x594255);
            b.shaft(
                    tip,
                    tip.subtract(out.scale(.055)).add(0, .105 - .24 * curl, 0),
                    .038,
                    .009,
                    0xffffff,
                    new Patch(1 + i * 2, 19, 2, 3));
            if (!f.simple()) {
                Vec3 tendon = wrist.add(side.scale(offset * .45)).add(out.scale(.078));
                b.shaft(tendon, base.add(out.scale(.066)), .009, .018, JOINT);
            }
        }
        Vec3 thumb = wrist.add(side.scale(.1)).add(0, .085, 0);
        Vec3 knuckle = thumb.add(side.scale(.187)).add(0, .08, 0).subtract(out.scale(.06));
        b.shaft(thumb, knuckle, .072, .051, 0xffffff, THUMB.slice(0, .6));
        Vec3 pad = knuckle.add(0, .12, 0).subtract(out.scale(.12 + curl * .1));
        b.shaft(knuckle, pad, .052, .018, 0xffffff, THUMB.slice(.6, 1));
        b.shaft(
                pad,
                pad.subtract(out.scale(.083)).add(0, .05 - .1 * curl, 0),
                .032,
                .006,
                0xffffff,
                new Patch(1, 19, 2, 3));
    }
}
