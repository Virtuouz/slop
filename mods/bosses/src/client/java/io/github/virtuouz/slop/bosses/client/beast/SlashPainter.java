package io.github.virtuouz.slop.bosses.client.beast;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.beast.Arc;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/**
 * A swipe. While she raises the blade, the edge of what it will reach lies on the ground and fills.
 * The blow leaves a slash in the air right over it: white hot while it hurts, then black with a
 * burning rim, and it falls apart.
 */
final class SlashPainter {
    // Over her feet: where the blade comes from and where it goes.
    private static final double HIGH = 2.9;
    private static final double LOW = 0.6;
    // How far inward the slash reaches, and how thick it stands at its edge.
    private static final double INSIDE = 0.4;
    private static final double THICK = 0.85;
    private static final double STEP = 5;
    private static final double FADES = 16;

    /** A color, by how near it is to the viewer. */
    private interface Tint {
        int at(Vec3 place);
    }

    private SlashPainter() {}

    static void paint(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        CompoundTag shape = effect.shape();
        Arc arc = Arc.load(shape, at);
        int warn = shape.getInt("warn");
        int blow = Math.max(1, shape.getInt("blow"));
        Land land = Land.of(effect);
        if (age < warn) {
            warning(paint, land, arc, age / warn);
            return;
        }
        double since = age - warn;
        double drawn = Math.min(1, (since + 1) / blow);
        double left = 1 - Paint.ease(since, blow + 1, blow + FADES);
        land.edge(paint.covering(Land.PLAIN), arc, 0.1, 0.02, Paint.alpha(Land.SUN, 0.8 * left));
        // It goes right through whoever is hit, who still has to see her.
        Tint black = edge -> Paint.alpha(0xFFFFFFFF, left * Math.max(0.25, paint.clear(edge)));
        cut(paint.covering("beast_slash"), arc, drawn, INSIDE, black, black);
        double hot = 1 - Paint.ease(since, blow - 1, blow + 4);
        if (hot > 0) {
            cut(
                    paint.glowing(Land.PLAIN),
                    arc,
                    drawn,
                    0.85,
                    edge -> Paint.light(Land.GOLD, hot * paint.clear(edge)),
                    edge -> Paint.light(Land.ORANGE, 0));
        }
    }

    /** Its edge at once, and all of it fills from her outward until the blow. */
    static void warning(Paint paint, Land land, Arc arc, double share) {
        Paint.Brush plain = paint.covering(Land.PLAIN);
        land.fill(plain, arc, 0, arc.radius(), 0.01, Paint.alpha(Land.BLACK, 0.4));
        land.fill(
                plain,
                arc,
                0,
                arc.radius() * share,
                0.02,
                Paint.alpha(Land.DEEP, 0.25),
                Paint.alpha(Land.SUN, 0.75));
        land.edge(plain, arc, 0.13, 0.03, Paint.alpha(Land.ORANGE, 1));
    }

    /**
     * @param drawn how much of the way the blade has gone
     * @param inside the share of its radius where it ends inward
     */
    private static void cut(
            Paint.Brush brush, Arc arc, double drawn, double inside, Tint outer, Tint inner) {
        if (arc.side() == 0) {
            sweep(brush, arc, arc.half(), -arc.half() * (2 * drawn - 1), inside, outer, inner);
            sweep(brush, arc, -arc.half(), arc.half() * (2 * drawn - 1), inside, outer, inner);
        } else {
            double start = arc.half() * arc.side();
            sweep(brush, arc, start, start * (1 - 2 * drawn), inside, outer, inner);
        }
    }

    private static void sweep(
            Paint.Brush brush,
            Arc arc,
            double start,
            double stop,
            double inside,
            Tint outer,
            Tint inner) {
        int steps = Math.max(1, (int) Math.ceil(Math.abs(stop - start) / STEP));
        for (int i = 0; i < steps; i++) {
            double a = start + (stop - start) * i / steps;
            double b = start + (stop - start) * (i + 1) / steps;
            double wholeA = Math.abs(a - start) / (arc.half() * 2);
            double wholeB = Math.abs(b - start) / (arc.half() * 2);
            // A sickle: thin where it begins and ends.
            double fullA = Math.pow(Math.sin(Math.PI * Math.clamp(wholeA, 0.04, 0.96)), 0.5);
            double fullB = Math.pow(Math.sin(Math.PI * Math.clamp(wholeB, 0.04, 0.96)), 0.5);
            double highA = HIGH + (LOW - HIGH) * wholeA;
            double highB = HIGH + (LOW - HIGH) * wholeB;
            Vec3 edgeA = arc.point(a, arc.radius()).add(0, highA, 0);
            Vec3 edgeB = arc.point(b, arc.radius()).add(0, highB, 0);
            // Two sheets that meet at the edge, so that it is seen from the side too.
            for (int side : new int[] {-1, 1}) {
                double inA = arc.radius() * (1 - (1 - inside) * fullA);
                double inB = arc.radius() * (1 - (1 - inside) * fullB);
                brush.face(
                        edgeA,
                        edgeB,
                        arc.point(b, inB).add(0, highB + side * THICK * fullB, 0),
                        arc.point(a, inA).add(0, highA + side * THICK * fullA, 0),
                        wholeA * 2,
                        0,
                        wholeB * 2,
                        1,
                        outer.at(edgeA),
                        inner.at(edgeA));
            }
        }
    }
}
