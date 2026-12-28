package io.github.virtuouz.slop.magic.client.paint;

import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.core.client.look.Facets.Patch;
import io.github.virtuouz.slop.core.client.look.Facets.Section;
import io.github.virtuouz.slop.magic.client.SpellPainters.Frame;
import net.minecraft.world.phys.Vec3;

/** Cast from a dead man's face. A knot of wicks burns down through the grey fat. */
public final class CorpseCandle {
    private static final Patch FACE = new Patch(1, 1, 12, 17);
    private static final Patch WAX = new Patch(15, 1, 12, 17);
    private static final Patch POOL = new Patch(1, 20, 12, 11);
    private static final Patch DRIP = new Patch(16, 21, 2, 8);

    private CorpseCandle() {}

    public static void draw(Facets b, Frame f) {
        f.paint(b, "wax");
        ManyHands.ring(b, f);
        Vec3 at = f.at();
        Vec3 along = f.shape().way();
        Vec3 side = new Vec3(-along.z, 0, along.x);
        double power = Math.min(1, f.age() / Math.max(1, f.shape().hits()));
        double height = 1.1 - .18 * f.age() / (f.left() + f.age());
        Section foot = new Section(at.add(0, .01, 0), side.scale(.46), along.scale(.46));
        Section base = new Section(at.add(0, .115, 0), side.scale(.357), along.scale(.357));
        Section top = new Section(at.add(0, height, 0), side.scale(.339), along.scale(.339));
        b.join(foot, base, 0xada7bd, WAX.slice(0, .12));
        b.face(base.a(), base.b(), top.b(), top.a(), 0xffffff, FACE);
        b.face(base.b(), base.c(), top.c(), top.b(), 0xd8d1d0, WAX);
        b.face(base.c(), base.d(), top.d(), top.c(), 0xece2d8, FACE);
        b.face(base.d(), base.a(), top.a(), top.d(), 0xc4bac5, WAX);
        b.cap(top, 0xffffff, POOL);
        b.shaft(
                at.add(0, .15, 0),
                at.add(0, .245, 0),
                .368,
                .366,
                f.color(),
                new Patch(1, 60, 5, 2));
        b.shaft(at.add(0, .192, 0), at.add(0, .222, 0), .372, .372, f.binding());
        for (int i = 0; i < 16; i++) {
            Vec3 face = along.yRot((float) (i / 4 * Math.PI / 2));
            Vec3 across = new Vec3(-face.z, 0, face.x);
            double offset = (i % 4 - 1.5) * .196;
            if (!f.simple()) {
                Vec3 pool = at.add(face.scale(.399)).add(across.scale(offset));
                double spread = .096 + .068 * Math.cos(i * 4);
                b.shaft(pool.add(0, .012, 0), pool.add(0, .057, 0), spread, spread * .77, 0xaaa0a4);
            }
            Vec3 lip = at.add(face.scale(.325)).add(across.scale(offset)).add(0, height + .033, 0);
            double length = (i % 4 == 0 ? .57 : .17) + .12 * Math.sin(5 * i + f.age() * .011);
            Vec3 drop = lip.add(face.scale(.047)).add(0, -length, 0);
            b.shaft(drop, lip, .041, .078, 0xffffff, DRIP);
            if (!f.simple()) b.shaft(drop.add(0, -.065, 0), drop, .023, .057, 0xe1dbde, DRIP);
        }
        Vec3 wick = at.add(0, height, 0);
        b.shaft(wick, wick.add(0, .16, 0), .045, .024, 0x291b30);
        double t = f.age() * (f.quiet() ? .13 : .47);
        double tall = (.56 + .47 * power) * Math.min(1, f.left() / 9);
        for (int i = 0; i < (f.simple() ? 2 : 4); i++) {
            double phase = t + 2.3 * i;
            Vec3 wind =
                    side.scale(.083 * Math.cos(phase))
                            .add(along.scale(.066 * Math.sin(t * .73 + i)));
            Vec3 root =
                    wick.add(0, .08, 0)
                            .add(side.scale(.149 * Math.sin(i * 2.1)))
                            .add(along.scale(i == 0 ? 0 : .149 * Math.cos(i * 2.1)));
            double length =
                    tall * (i == 0 ? 1 : .46 + .17 * Math.sin(phase))
                            + .065 * Math.sin(phase * 1.5);
            Vec3 belly = root.add(0, length * .36, 0).add(wind.scale(.46));
            Vec3 neck = root.add(0, length * .68, 0).add(wind);
            Vec3 tip =
                    root.add(0, length, 0)
                            .add(wind.scale(1.75))
                            .add(side.scale(.145 * Math.sin(phase - 2)));
            double width = (i == 0 ? .118 : .05) * (1 + .19 * Math.cos(phase));
            int color = blue(power * (i == 0 ? .89 : .55));
            plume(b, root, belly, side, along, width * .55, width, blue(power * .5));
            plume(b, belly, neck, side, along, width, width * .39, color);
            plume(b, neck, tip, side, along, width * .39, 0, blue(Math.min(1, power + .46)));
            if (i == 0) {
                for (int j = 0; j < 4; j++) {
                    Vec3 beyond = side.yRot((float) (j * Math.PI / 2));
                    Vec3 hot = belly.add(beyond.scale(width * 1.05));
                    Vec3 lick = neck.add(beyond.scale(width * .48));
                    plume(
                            b,
                            root.add(beyond.scale(width * .5)),
                            hot,
                            side,
                            along,
                            0,
                            width * .48,
                            0xacfaff);
                    plume(b, hot, lick, side, along, width * .48, 0, 0xfff9dd);
                }
            }
        }
        if (!f.simple())
            for (int i = 0; i < 6; i++) {
                double v = (f.age() * .047 + i / 6.0) % 1;
                Vec3 p =
                        wick.add(side.scale(.23 * Math.sin(i * 7 + v * 2)))
                                .add(along.scale(.18 * Math.cos(i * 4)))
                                .add(0, v * tall * 1.35, 0);
                b.shaft(p, p.add(0, .086, 0), .024 * (1 - v), 0, blue(power));
            }
    }

    // Join the tongues of fire without shaded end caps across the flame.
    private static void plume(
            Facets b, Vec3 start, Vec3 end, Vec3 x, Vec3 z, double a, double r, int color) {
        Section low = new Section(start, x.scale(a), z.scale(a));
        Section high = new Section(end, x.scale(r), z.scale(r));
        b.face(low.a(), low.b(), high.b(), high.a(), color);
        b.face(low.b(), low.c(), high.c(), high.b(), color);
        b.face(low.c(), low.d(), high.d(), high.c(), color);
        b.face(low.d(), low.a(), high.a(), high.d(), color);
    }

    private static int blue(double power) {
        return ((int) (50 + 205 * power) << 16) | ((int) (138 + 117 * power) << 8) | 255;
    }

    public static void burst(Facets b, Frame f) {
        f.paint(b, "wax");
        double t = f.age() / 12;
        int count = f.simple() ? 12 : 32;
        for (int i = 0; i < count; i++) {
            double angle = i * Math.PI * 2 / count;
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            double distance = f.shape().width() * (1 - Math.pow(1 - t, 3));
            Vec3 point =
                    f.at().add(out.scale(distance))
                            .add(0, .1 + (.5 + .32 * Math.sin(i * 8)) * Math.sin(t * 3.14), 0);
            Vec3 tail = point.subtract(out.scale(.87 * (1 - t)));
            b.shaft(
                    tail,
                    point,
                    .065 * (1 - t),
                    0,
                    i % 4 == 0 ? f.binding() : blue(f.shape().health()));
            if (!f.simple()) {
                Vec3 shard = point.add(0, 1.1 * Math.sin(t * 3.14), 0);
                b.shaft(shard, shard.add(out.scale(.25)), .092 * (1 - t), .017, 0xe3dad5, DRIP);
            }
        }
    }
}
