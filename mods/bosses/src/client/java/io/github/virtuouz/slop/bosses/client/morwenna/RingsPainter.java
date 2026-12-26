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
 * Morwenna's rings of fire, all of them in one drawing. The next rings lie on the ground between
 * bright borders, and the black fills each from the inside as its time runs out; the border of the
 * one after them glows faintly. Then black flame stands on all of it, and sinks at once when it no
 * longer hurts: ground without a mark is safe. Near their tips the flames stand apart, so that
 * whoever is behind them still sees her.
 */
public final class RingsPainter {
    private static final double SLICE = 0.5;
    // Blocks that one picture of the flames and of the ground covers.
    private static final double FLAME = 6;
    private static final double GROUND = 4;
    private static final double SCORCH = 4;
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
            float ready = course.first();
            if (left > ready + course.beat() || left < -course.burn() - FireRings.Course.SINK) {
                continue;
            }
            Band band = rings.band(ring);
            if (left > ready) {
                // Not marked yet. Its inner border is the other's outer one.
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
            double sink = Math.max(0, (-left - course.burn()) / FireRings.Course.SINK);
            if (left < RISE) {
                double up = Math.min(1, 1 - left / RISE);
                flames(paint, at, band, ring, age, course.height() * up * (1 - sink));
            }
            if (left <= 0) {
                scorch(paint, at, band, 1 - sink);
            }
        }
    }

    private static Vec3 point(Vec3 at, Band band, int i, double radius, double y) {
        return new Vec3(at.x + band.cos[i] * radius, y, at.z + band.sin[i] * radius);
    }

    /** The black, as far out as the time has run. */
    private static void fill(Paint paint, Vec3 at, Band band, double share) {
        double wide = band.outer - band.inner;
        lay(paint.solid("black_flame_ground"), at, band, wide * share, GROUND, GROUND, -1);
    }

    /**
     * The ground under the flames: black that frays out to both sides, where they have their foot.
     */
    private static void scorch(Paint paint, Vec3 at, Band band, double strength) {
        double wide = band.outer - band.inner;
        Paint.Brush ash = paint.covering("black_flame_scorch");
        lay(ash, at, band, wide, SCORCH, wide, Paint.alpha(0xFFFFFF, strength));
    }

    /**
     * A picture on the ground of a ring. Where the land is level, one face goes all the way out.
     *
     * @param reach how far out from the inner border
     * @param along blocks that the picture covers around her, and {@code across} outward
     */
    private static void lay(
            Paint.Brush brush,
            Vec3 at,
            Band band,
            double reach,
            double along,
            double across,
            int color) {
        double around = Math.max(1, Math.round(band.outer * Math.PI * 2 / along));
        int slices = Math.min(band.heights.length, Mth.ceil(reach / SLICE));
        for (int i = 0; i < band.pieces; i++) {
            int next;
            for (int slice = 0; slice < slices; slice = next) {
                double ground = band.heights[slice][i];
                next = slice + 1;
                while (next < slices && band.heights[next][i] == ground) {
                    next++;
                }
                if (Double.isNaN(ground)) {
                    continue;
                }
                double y = ground + Paint.LIFT;
                double from = slice * SLICE;
                double to = Math.min(reach, next * SLICE);
                brush.face(
                        point(at, band, i, band.inner + from, y),
                        point(at, band, i + 1, band.inner + from, y),
                        point(at, band, i + 1, band.inner + to, y),
                        point(at, band, i, band.inner + to, y),
                        i * around / band.pieces,
                        from / across,
                        (i + 1) * around / band.pieces,
                        to / across,
                        color,
                        color);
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

    /** Flames right before the eye stay low, so that they don't hide everything behind them. */
    private static double low(Vec3 camera, Vec3 flame) {
        double away = Math.hypot(flame.x - camera.x, flame.z - camera.z);
        return Mth.lerp(Paint.ease(away, 0.8, 3), 0.35, 1);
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
            double after = tall * low(paint.camera(), point(at, band, 0, radius, 0));
            for (int i = 0; i < band.pieces; i++) {
                double before = after;
                after = tall * low(paint.camera(), point(at, band, i + 1, radius, 0));
                double y = band.height(radius, i);
                if (Double.isNaN(y)) {
                    continue;
                }
                // Sunk in a little, so that no step of the land shows under it.
                double low = y - 0.4;
                fire.face(
                        point(at, band, i, radius, y + before),
                        point(at, band, i + 1, radius, y + after),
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
