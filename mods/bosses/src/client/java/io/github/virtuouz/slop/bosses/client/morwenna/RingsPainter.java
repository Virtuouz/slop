package io.github.virtuouz.slop.bosses.client.morwenna;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.client.attack.AttackEffectRenderer;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import io.github.virtuouz.slop.bosses.morwenna.FireRings;
import io.github.virtuouz.slop.bosses.morwenna.MorwennaAttacks;
import io.github.virtuouz.slop.bosses.morwenna.RingGround;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Morwenna's rings of fire, all of them in one drawing. The next ring lies on the ground between
 * two bright borders, and the black fills it from the inside as its time runs out; the border of
 * the one after it glows faintly. Then black flame stands on all of it, and sinks at once when it
 * no longer hurts: ground without a mark is safe.
 */
public final class RingsPainter {
    private static final double SLICE = 0.5;
    // Blocks that one picture of the flames and of the ground covers.
    private static final double FLAME = 6;
    private static final double GROUND = 4;
    private static final double BORDER = 0.4;
    private static final int MOMENTS = 4;
    // Ticks the flames take to stand, and how long each moment of them is shown.
    private static final float RISE = 3;
    private static final int MOMENT_TICKS = 2;
    // Behind each other, from the inner border to the outer.
    private static final int WALLS = 3;

    private RingsPainter() {}

    public static void register() {
        AttackEffectRenderer.register(MorwennaAttacks.FIRE_RINGS, RingsPainter::paint);
    }

    /** What is worked out once: where each ring lies on the land. */
    private static final class Rings {
        final FireRings.Course course;
        final RingGround ground;
        final Band[] bands;

        Rings(AttackEffect effect, Vec3 at) {
            course = FireRings.Course.load(effect.shape());
            ground = new RingGround(effect.level(), at);
            bands = new Band[course.count()];
        }

        Band band(int ring) {
            if (bands[ring] == null) {
                bands[ring] = new Band(this, ring);
            }
            return bands[ring];
        }
    }

    /** One ring, cut into short pieces around and narrow slices outward. */
    private static final class Band {
        final double inner;
        final double outer;
        final int pieces;
        final double[] cos;
        final double[] sin;
        // The ground under the middle of each piece of each slice, NaN over a hole.
        final double[][] heights;

        Band(Rings rings, int ring) {
            inner = rings.course.inner(ring);
            outer = rings.course.outer(ring);
            pieces = Math.max(16, Mth.ceil(outer * Mth.TWO_PI / 0.75));
            cos = new double[pieces + 1];
            sin = new double[pieces + 1];
            for (int i = 0; i <= pieces; i++) {
                cos[i] = Math.cos(Math.PI * 2 * i / pieces);
                sin[i] = Math.sin(Math.PI * 2 * i / pieces);
            }
            heights = new double[Mth.ceil((outer - inner) / SLICE)][pieces];
            for (int slice = 0; slice < heights.length; slice++) {
                double radius = inner + (slice + 0.5) * SLICE;
                for (int i = 0; i < pieces; i++) {
                    double angle = Math.PI * 2 * (i + 0.5) / pieces;
                    heights[slice][i] =
                            rings.ground
                                    .at(
                                            rings.ground.middle().x + radius * Math.cos(angle),
                                            rings.ground.middle().z + radius * Math.sin(angle))
                                    .ground();
                }
            }
        }

        double height(double radius, int piece) {
            int slice = Math.clamp((int) ((radius - inner) / SLICE), 0, heights.length - 1);
            return heights[slice][Math.floorMod(piece, pieces)];
        }
    }

    private static void paint(
            Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        if (!(effect.drawing instanceof Rings)) {
            effect.drawing = new Rings(effect, at);
        }
        Rings rings = (Rings) effect.drawing;
        FireRings.Course course = rings.course;
        for (int ring = 0; ring < course.count(); ring++) {
            float left = course.burnsFrom(ring) - age;
            float ready = ring == 0 ? course.first() : course.beat();
            if (left > ready + course.beat() || left < -course.burn() - FireRings.Course.SINK) {
                continue;
            }
            Band band = rings.band(ring);
            if (left > ready) {
                // The one after the next. Its inner border is the other's outer one.
                double strength = 0.25 + 0.3 * (1 - (left - ready) / course.beat());
                border(paint, at, band, band.outer, true, strength);
                continue;
            }
            if (left > 0) {
                fill(paint, at, band, 1 - left / ready);
                if (band.inner > 0) {
                    border(paint, at, band, band.inner, false, 1);
                }
                border(paint, at, band, band.outer, true, 1);
            }
            if (left < RISE) {
                double up = Math.min(1, 1 - left / RISE);
                double sink = (-left - course.burn()) / FireRings.Course.SINK;
                flames(paint, at, band, ring, age, course.height() * up * (1 - Math.max(0, sink)));
            }
        }
    }

    private static Vec3 point(Vec3 at, Band band, int i, double radius, double y) {
        return new Vec3(at.x + band.cos[i] * radius, y, at.z + band.sin[i] * radius);
    }

    /** The black, as far out as the time has run. */
    private static void fill(Paint paint, Vec3 at, Band band, double share) {
        Paint.Brush black = paint.solid("black_flame_ground");
        double end = band.inner + (band.outer - band.inner) * share;
        double around = Math.max(1, Math.round(band.outer * Math.PI * 2 / GROUND));
        for (int slice = 0; slice < band.heights.length; slice++) {
            double from = band.inner + slice * SLICE;
            double to = Math.min(end, Math.min(band.outer, from + SLICE));
            if (to <= from) {
                break;
            }
            for (int i = 0; i < band.pieces; i++) {
                double y = band.heights[slice][i] + Paint.LIFT;
                if (Double.isNaN(y)) {
                    continue;
                }
                black.face(
                        point(at, band, i, from, y),
                        point(at, band, i + 1, from, y),
                        point(at, band, i + 1, to, y),
                        point(at, band, i, to, y),
                        i * around / band.pieces,
                        from / GROUND,
                        (i + 1) * around / band.pieces,
                        to / GROUND,
                        -1,
                        -1);
            }
        }
    }

    /**
     * @param outward its rays point away from the middle, and all of it lies inside of its radius
     */
    private static void border(
            Paint paint, Vec3 at, Band band, double radius, boolean outward, double strength) {
        Paint.Brush line = paint.solid("black_flame_border");
        int color = Paint.light(-1, strength);
        double bright = outward ? radius - BORDER : radius + BORDER;
        double around = Math.max(1, Math.round(radius * Math.PI * 2 / 2));
        for (int i = 0; i < band.pieces; i++) {
            double y = band.height((radius + bright) / 2, i) + Paint.LIFT * 1.6;
            if (Double.isNaN(y)) {
                continue;
            }
            line.face(
                    point(at, band, i, bright, y),
                    point(at, band, i + 1, bright, y),
                    point(at, band, i + 1, radius, y),
                    point(at, band, i, radius, y),
                    i * around / band.pieces,
                    outward ? 0 : 1,
                    (i + 1) * around / band.pieces,
                    outward ? 1 : 0,
                    color,
                    color);
        }
    }

    /** Walls of flame behind each other, each closed all around. */
    private static void flames(
            Paint paint, Vec3 at, Band band, int ring, float age, double height) {
        if (height <= 0.05) {
            return;
        }
        Paint.Brush fire = paint.solid("black_flame_wall");
        for (int wall = 0; wall < WALLS; wall++) {
            double radius =
                    band.inner + (band.outer - band.inner) * (0.12 + 0.76 * wall / (WALLS - 1));
            double around = Math.max(1, Math.round(radius * Math.PI * 2 / FLAME));
            int step = (int) (age / MOMENT_TICKS) + wall + ring;
            int moment = Math.floorMod(step, MOMENTS);
            double slide = Paint.random(step, wall);
            // The picture ends a little above the highest tongue.
            double tall = height * (0.95 + 0.25 * Paint.random(step, 7 + wall));
            double top = (moment + 0.01) / MOMENTS;
            double foot = (moment + 0.99) / MOMENTS;
            for (int i = 0; i < band.pieces; i++) {
                double y = band.height(radius, i);
                if (Double.isNaN(y)) {
                    continue;
                }
                // Sunk in a little, so that no step of the land shows under it.
                double low = y - 0.4;
                fire.face(
                        point(at, band, i, radius, y + tall),
                        point(at, band, i + 1, radius, y + tall),
                        point(at, band, i + 1, radius, low),
                        point(at, band, i, radius, low),
                        i * around / band.pieces + slide,
                        top,
                        (i + 1) * around / band.pieces + slide,
                        foot,
                        -1,
                        -1);
            }
        }
    }
}
