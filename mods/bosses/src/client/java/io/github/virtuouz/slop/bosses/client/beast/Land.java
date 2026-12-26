package io.github.virtuouz.slop.bosses.client.beast;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.beast.Arc;
import io.github.virtuouz.slop.bosses.beast.Ground;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What her effects lay on the ground. Other than {@link Paint#onGround} it stays under a roof, as
 * she does.
 */
final class Land {
    // The colors of the rim of her black sun.
    static final int WHITE = 0xFFFFFAE4;
    static final int GOLD = 0xFFFFD676;
    static final int ORANGE = 0xFFFF8A26;
    static final int SUN = 0xFFE84C3A;
    static final int DEEP = 0xFF700C10;
    static final int BLACK = 0xFF060302;

    /** All white, for whatever has only a color. */
    static final String PLAIN = "bula_plain";

    private static final double STEP = 12;

    private final Level level;
    private final Map<Long, Double> heights = new HashMap<>();
    private Object made;
    private Object by;

    private Land(Level level) {
        this.level = level;
    }

    /** The one of this effect. */
    static Land of(AttackEffect effect) {
        if (!(effect.drawing instanceof Land)) {
            effect.drawing = new Land(effect.level());
        }
        return (Land) effect.drawing;
    }

    /** Works something out once, and again only when what it depends on changes. */
    @SuppressWarnings("unchecked") // each effect keeps one kind of thing
    <T> T once(Object key, Supplier<T> make) {
        if (made == null || !Objects.equals(by, key)) {
            made = make.get();
            by = key;
        }
        return (T) made;
    }

    Vec3 on(Vec3 at, double lift) {
        double y =
                heights.computeIfAbsent(
                        BlockPos.asLong(Mth.floor(at.x), Mth.floor(at.y), Mth.floor(at.z)),
                        key -> Ground.surface(level, at.x, at.z, at.y).y);
        return new Vec3(at.x, y + Paint.LIFT + lift, at.z);
    }

    /** All of an arc between two distances from its middle, in one color. */
    void fill(Paint.Brush brush, Arc arc, double from, double to, double lift, int color) {
        fill(brush, arc, from, to, lift, color, color);
    }

    void fill(
            Paint.Brush brush,
            Arc arc,
            double from,
            double to,
            double lift,
            int inside,
            int outside) {
        if (to <= from) {
            return;
        }
        int steps = Math.max(1, (int) Math.ceil(arc.half() * 2 / STEP));
        int rings = Math.max(1, (int) Math.ceil(to - from));
        for (int i = 0; i < steps; i++) {
            double a = arc.half() * (2.0 * i / steps - 1);
            double b = arc.half() * (2.0 * (i + 1) / steps - 1);
            for (int ring = 0; ring < rings; ring++) {
                double near = Mth.lerp((double) ring / rings, from, to);
                double far = Mth.lerp((ring + 1.0) / rings, from, to);
                brush.face(
                        on(arc.point(a, near), lift),
                        on(arc.point(b, near), lift),
                        on(arc.point(b, far), lift),
                        on(arc.point(a, far), lift),
                        0,
                        0,
                        1,
                        1,
                        mix(inside, outside, (double) ring / rings),
                        mix(inside, outside, (ring + 1.0) / rings));
            }
        }
    }

    /** Its edge: along its far end, and along both sides if it is no whole circle. */
    void edge(Paint.Brush brush, Arc arc, double wide, double lift, int color) {
        fill(brush, arc, arc.radius() - wide, arc.radius(), lift, color);
        if (arc.half() >= 180) {
            return;
        }
        for (int side : new int[] {-1, 1}) {
            Vec3 way = arc.point(side * arc.half(), 1).subtract(arc.at());
            Vec3 across = new Vec3(way.z, 0, -way.x).scale(wide * side);
            for (double s = 0; s < arc.radius(); s++) {
                Vec3 from = arc.at().add(way.scale(s));
                Vec3 to = arc.at().add(way.scale(Math.min(arc.radius(), s + 1)));
                brush.face(
                        on(from, lift),
                        on(from.add(across), lift),
                        on(to.add(across), lift),
                        on(to, lift),
                        0,
                        0,
                        1,
                        1,
                        color,
                        color);
            }
        }
    }

    /** A round picture, following the land. */
    void disc(Paint.Brush brush, Vec3 middle, double radius, double turn, double lift, int color) {
        int steps = 24;
        int rings = Math.max(2, (int) Math.ceil(radius * 1.5));
        for (int i = 0; i < steps; i++) {
            double a = Math.PI * 2 * i / steps;
            double b = Math.PI * 2 * (i + 1) / steps;
            for (int ring = 0; ring < rings; ring++) {
                double near = (double) ring / rings;
                double far = (ring + 1.0) / rings;
                Vec3[] at = new Vec3[4];
                double[][] uv = new double[4][];
                for (int k = 0; k < 4; k++) {
                    double angle = k == 0 || k == 3 ? a : b;
                    double out = k < 2 ? near : far;
                    at[k] =
                            on(
                                    middle.add(
                                            Math.cos(angle) * out * radius,
                                            0,
                                            Math.sin(angle) * out * radius),
                                    lift);
                    uv[k] =
                            new double[] {
                                0.5 + Math.cos(angle + turn) * out * 0.5,
                                0.5 + Math.sin(angle + turn) * out * 0.5
                            };
                }
                brush.quad(at, uv, color);
            }
        }
    }

    static int mix(int from, int to, double share) {
        return net.minecraft.util.FastColor.ARGB32.lerp((float) share, from, to);
    }
}
