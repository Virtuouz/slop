package io.github.virtuouz.slop.magic.client.paint;

import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.core.client.look.Facets.Section;
import io.github.virtuouz.slop.magic.client.SpellPainters.Frame;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The wand's light and the iron it drives through a target. */
public final class Wand {
    private static final int IRON = 0x322c40;
    private static final int EDGE = 0xcfc6c1;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private Wand() {}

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
        if (!f.simple() && flown > 2 && head.distanceToSqr(b.eye()) > 5) {
            b.shaft(head, head.subtract(way.scale(1.08)), .071, 0, f.color());
        }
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
        Vec3 point = head.add(way.scale(length));
        Vec3 start = head.add(way.scale(.17 * scale));
        Vec3 bevel = point.subtract(way.scale(.41 * scale));
        b.shaft(start, bevel, .115 * scale, .068 * scale, IRON);
        b.shaft(bevel, point, .069 * scale, 0, EDGE);
        for (int s = -1; s <= 1; s += 2) {
            b.shaft(
                    start.add(side.scale(.117 * scale * s)),
                    bevel.add(side.scale(.069 * scale * s)),
                    .031 * scale,
                    .009 * scale,
                    f.color());
        }
        b.shaft(
                start.add(up.scale(.114 * scale)),
                bevel.add(up.scale(.067 * scale)),
                .014 * scale,
                .007 * scale,
                EDGE);
        b.shaft(start, start.add(way.scale(.126 * scale)), .148 * scale, .125 * scale, f.color());
        b.shaft(head, start, .235 * scale, .21 * scale, IRON);
        b.shaft(head, head.add(way.scale(.041 * scale)), .243 * scale, .243 * scale, EDGE);
        b.shaft(
                head.add(way.scale(.09 * scale)),
                head.add(way.scale(.143 * scale)),
                .231 * scale,
                .224 * scale,
                f.binding());
        Vec3 back = head.subtract(way.scale(.019 * scale));
        b.shaft(head, back, .213 * scale, .209 * scale, IRON);
        b.shaft(back, back.subtract(way.scale(.02 * scale)), .147 * scale, .14 * scale, f.color());
        b.shaft(
                back.subtract(way.scale(.021 * scale)),
                back.subtract(way.scale(.044 * scale)),
                .07 * scale,
                .059 * scale,
                f.binding());
    }

    public static void tongue(Facets b, Frame f, Vec3 root, boolean firstPerson) {
        if (!(f.target() instanceof LivingEntity caster)) return;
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
        double phase = f.age() * (f.quiet() ? .21 : .45);
        double lick = .84 + .15 * Math.sin(phase);
        Vec3 along = ahead.scale(lick * scale);
        Vec3 wide = side.scale(scale).add(up.scale(scale * (firstPerson ? .48 : -.63)));
        Vec3 high = up.scale(scale);
        Vec3 bend = root.add(along.scale(.29)).subtract(high.scale(.075));
        Vec3 fork = root.add(along.scale(.63)).add(high.scale(.017 + .058 * Math.sin(phase - .9)));
        Section lip = new Section(root, wide.scale(.061), high.scale(.055));
        Section middle = new Section(bend, wide.scale(.127), high.scale(.046));
        Section split = new Section(fork, wide.scale(.098), high.scale(.031));
        b.join(lip, middle, 0xc56319);
        b.join(middle, split, f.color());
        b.shaft(
                root.lerp(bend, .38),
                root.lerp(bend, .65),
                .094 * scale,
                .101 * scale,
                f.binding());
        for (int s = -1; s <= 1; s += 2) {
            Vec3 start = fork.add(wide.scale(.05 * s));
            Vec3 joint = fork.add(along.scale(.31)).add(wide.scale(.184 * s)).add(high.scale(.19));
            Vec3 tip =
                    fork.add(along.scale(.56))
                            .add(wide.scale(.28 * s))
                            .add(high.scale(.18 + .13 * Math.sin(phase - 1.7 + s * .45)));
            b.shaft(start, joint, .056 * scale, .042 * scale, f.color());
            b.shaft(joint, tip, .043 * scale, 0, 0xffec7b);
            if (!f.simple()) {
                b.shaft(
                        bend.add(wide.scale(s * .122)),
                        start,
                        .016 * scale,
                        .014 * scale,
                        0xffec7b);
            }
        }
    }
}
