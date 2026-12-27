package io.github.virtuouz.slop.bosses.client.wound;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Terrain;
import io.github.virtuouz.slop.bosses.client.attack.AttackEffectRenderer;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import io.github.virtuouz.slop.bosses.wound.WoundLook;
import io.github.virtuouz.slop.bosses.wound.Wounds;
import io.github.virtuouz.slop.core.client.BossTrails;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/**
 * Draws a {@link Wounds Wound}: the tear and its echoes, the fist, the ring that shuts, its light
 * and its embers. One in the air turns to whoever looks at it, so that nobody sees it from its
 * edge.
 *
 * <p>All sizes were drawn in pixels, 16 to a block, for a tear of {@link #USUAL} blocks.
 */
public final class WoundPainter {
    private static final double USUAL = 12.5;
    private static final double HALF = USUAL * 8;

    // The edge is torn in so many steps, each of which is drawn in a few pieces.
    private static final int STEPS = 26;
    private static final int NEAR = 40;
    private static final int FAR = 80;

    // The lines of its rim, inward from the edge, in pixels.
    private static final double[] RIM = {0, 3, 6, 8.5};
    private static final double OUTLINE = 2.6;
    private static final int DEEPER = 0xFFC49CB4;
    private static final int SEGMENTS = 28;
    private static final int FLOATING = 16;
    private static final int FLOATS_FOR = 22;
    // Of the time it takes to close: until then it only narrows, and then it falls to pieces.
    private static final double NARROWS = 0.35;
    // So long after the fist lets go nothing is left on the ground.
    private static final int SCAR = 44;
    private static final int SHARDS = 26;
    private static final double GRAVITY = 0.035;

    private static final ResourceLocation TRAIL_STYLE = SlopBosses.id("wound_fist");
    // How long before and after the blow its light can be seen, in ticks.
    private static final double TRAIL = 9;
    private static final int FINS = 5;
    private static final int CRUMBS = 26;
    private static final double CRUMBLES_FOR = 26;
    private static final int CHIPS = 16;
    private static final double CHIPS_FOR = 15;

    private WoundPainter() {}

    public static void register() {
        AttackEffectRenderer.register(Wounds.KIND, WoundPainter::paint);
    }

    /** A piece of level ground, from one corner to the other. */
    private record Ground(double x0, double z0, double x1, double z1, double y) {}

    /** What stays the same for one Wound, worked out once. */
    private static final class Drawing {
        final WoundLook look;
        final WoundTextures art;
        final Vec3 ground;
        final String skin;
        final boolean left;
        final float yaw;
        final int stays;
        final int worn;
        final int hits;
        final CompoundTag shape;
        final int seed;
        final List<Ground> lit;
        final List<Ground> marked;
        final double[] around = new double[SEGMENTS + 1];

        Drawing(AttackEffect effect, Vec3 at) {
            shape = effect.shape();
            look = Wounds.lookOf(shape);
            art = WoundTextures.of(look.colors());
            ground = at;
            skin = shape.getString("skin");
            left = shape.getBoolean("left");
            yaw = shape.getFloat("yaw");
            stays = shape.getInt("stays");
            worn = shape.getInt("worn");
            hits = shape.getInt("hits");
            seed = shape.getInt("seed");
            double radius = look.ring().radius();
            lit = ground(effect.level(), at, radius == 0 ? 0 : look.ring().light());
            marked = ground(effect.level(), at, radius);
            for (int i = 0; i <= SEGMENTS; i++) {
                double angle = Math.PI * 2 * i / SEGMENTS;
                double height =
                        Terrain.height(
                                effect.level(),
                                at.x + Math.cos(angle) * radius,
                                at.z + Math.sin(angle) * radius,
                                at.y);
                around[i] = Double.isNaN(height) ? at.y : height;
            }
        }
    }

    static void paint(Paint paint, AttackEffect effect, Vec3 at, float age, float partialTick) {
        // It is told anew how it goes home.
        if (!(effect.drawing instanceof Drawing before) || before.shape != effect.shape()) {
            effect.drawing = new Drawing(effect, at);
        }
        Drawing drawing = (Drawing) effect.drawing;
        WoundLook look = drawing.look;
        boolean lets = effect.stage() >= Wounds.LETS_GO;
        double letsGo =
                lets
                        ? age - effect.stageAge() - partialTick
                        // By itself, if nobody sends it home before.
                        : look.warnTicks() + drawing.stays;
        double worn =
                drawing.worn == 0
                        ? 0
                        : Math.min(
                                1, (lets ? drawing.hits : effect.stage()) / (double) drawing.worn);
        WoundPose pose = WoundPose.at(look, drawing.stays, age, letsGo, worn);
        Vec3 way = Vec3.directionFromRotation(0, drawing.yaw);
        Vec3 middle =
                look.flat()
                        ? at.add(0, 0.12, 0)
                        : at.add(way.scale(-look.behind())).add(0, look.height(), 0);
        ring(paint, drawing, at, pose, age, letsGo);
        tear(paint, drawing, middle, way, pose, age, letsGo);
        if (look.fist().size() > 0 && pose.reach() > 0) {
            fist(paint, effect, drawing, at, middle, way, pose, age, partialTick);
            dust(paint, effect, drawing, at, pose, age, partialTick);
            if (age < letsGo) {
                trail(paint, drawing, at, middle, way, age);
            }
        }
    }

    // The ground

    private static void ring(
            Paint paint, Drawing drawing, Vec3 at, WoundPose pose, double age, double letsGo) {
        WoundLook look = drawing.look;
        double radius = look.ring().radius();
        if (radius == 0) {
            return;
        }
        double warn = look.warnTicks();
        double since = age - warn;
        // One that never strikes just goes out.
        boolean strikes = letsGo > warn;
        double left = 1 - Paint.ease(age, letsGo, letsGo + 14);
        double power =
                (0.45 + 0.35 * Paint.ease(age, 0, warn)) * Paint.ease(age, 0, 2)
                        + 0.25 * Math.max(0, 1 - Math.abs(since) / 3);
        if (since > 0) {
            power = Mth.lerp(Paint.ease(since, 3, 12), power, 0.12 + 0.18 * pose.power());
        }
        power *= (0.94 + 0.06 * Math.sin(age * 0.9)) * left;
        if (power > 0.02) {
            Paint.Brush brush = paint.glowing(drawing.art.light());
            int color = Paint.light(-1, power * 0.7);
            for (Ground piece : drawing.lit) {
                lay(brush, piece, at, look.ring().light(), 0, 0, 1, 1, 0.02, color);
            }
        }
        if (since > 7 && strikes) {
            // The scar burns away without any light. It says that this is over.
            double gone = Paint.ease(age, letsGo + 8, letsGo + SCAR);
            if (gone < 1) {
                mark(
                        paint.dissolving(drawing.art.ring()),
                        drawing,
                        at,
                        WoundTextures.STEPS,
                        0.03,
                        Paint.alpha(-1, 0.1 + 0.9 * gone));
            }
        } else if (age < letsGo) {
            double shut = 1 - Math.max(0, pose.shut());
            int step = (int) Math.round(shut * (WoundTextures.STEPS - 1));
            mark(paint.solid(drawing.art.ring()), drawing, at, step, 0.05, -1);
        }
        curtain(paint, drawing, at, age, since, letsGo);
    }

    /** One step of the ring on all the ground under it. */
    private static void mark(
            Paint.Brush brush, Drawing drawing, Vec3 at, int step, double lift, int color) {
        double u = step % WoundTextures.COLUMNS / (double) WoundTextures.COLUMNS;
        double v = step / WoundTextures.COLUMNS / (double) WoundTextures.ROWS;
        for (Ground piece : drawing.marked) {
            lay(
                    brush,
                    piece,
                    at,
                    drawing.look.ring().radius(),
                    u,
                    v,
                    u + 1.0 / WoundTextures.COLUMNS,
                    v + 1.0 / WoundTextures.ROWS,
                    lift,
                    color);
        }
    }

    /**
     * The light that stands on the ring, whose sparks rise, and which burns away after the blow.
     */
    private static void curtain(
            Paint paint, Drawing drawing, Vec3 at, double age, double since, double letsGo) {
        WoundLook look = drawing.look;
        double gone = Math.max(Paint.ease(since, 1, 9), Paint.ease(age, letsGo, letsGo + 6));
        double high =
                look.ring().curtain()
                        * (0.65 + 0.35 * Paint.ease(age, 0, look.warnTicks() * 0.67))
                        * Paint.ease(age, 0, 3);
        if (gone >= 1 || high <= 0) {
            return;
        }
        double radius = look.ring().radius();
        double foot = high * 0.13 * (1 - gone);
        Paint.Brush line = paint.solid(drawing.art.plain());
        int edge = WoundTextures.opaque(look.colors().edge());
        for (int i = 0; i < SEGMENTS; i++) {
            wall(line, drawing, at, radius, i, 0, foot, 0, 1, edge, edge);
        }
        Paint.Brush sparks = paint.dissolving(drawing.art.sparks());
        double run = age * 0.55 / WoundTextures.SPARKS;
        double cells = high * 16 / 3 / WoundTextures.SPARKS;
        int low = Paint.alpha(-1, 0.28 + gone);
        int top = Paint.alpha(-1, 1);
        for (int i = 0; i < SEGMENTS; i++) {
            wall(sparks, drawing, at, radius, i, foot, high * 0.77, run + cells, run, low, top);
        }
    }

    private static void wall(
            Paint.Brush brush,
            Drawing drawing,
            Vec3 at,
            double radius,
            int i,
            double from,
            double to,
            double v0,
            double v1,
            int low,
            int high) {
        double one = Math.PI * 2 * i / SEGMENTS;
        double two = Math.PI * 2 * (i + 1) / SEGMENTS;
        double cells = radius * Math.PI * 2 * 16 / 5 / WoundTextures.SPARKS / SEGMENTS;
        double x0 = at.x + Math.cos(one) * radius;
        double z0 = at.z + Math.sin(one) * radius;
        double x1 = at.x + Math.cos(two) * radius;
        double z1 = at.z + Math.sin(two) * radius;
        double y0 = drawing.around[i];
        double y1 = drawing.around[i + 1];
        brush.corner(x0, y0 + from, z0, i * cells, v0, low);
        brush.corner(x1, y1 + from, z1, (i + 1) * cells, v0, low);
        brush.corner(x1, y1 + to, z1, (i + 1) * cells, v1, high);
        brush.corner(x0, y0 + to, z0, i * cells, v1, high);
    }

    /** Lays a part of a picture on a piece of ground, the whole of it reaching so far round. */
    private static void lay(
            Paint.Brush brush,
            Ground piece,
            Vec3 at,
            double reach,
            double u0,
            double v0,
            double u1,
            double v1,
            double lift,
            int color) {
        double y = piece.y + lift;
        double left = u0 + (u1 - u0) * (piece.x0 - at.x + reach) / (2 * reach);
        double right = u0 + (u1 - u0) * (piece.x1 - at.x + reach) / (2 * reach);
        double top = v0 + (v1 - v0) * (piece.z0 - at.z + reach) / (2 * reach);
        double bottom = v0 + (v1 - v0) * (piece.z1 - at.z + reach) / (2 * reach);
        Vec3 a = new Vec3(piece.x0, y, piece.z1);
        Vec3 b = new Vec3(piece.x1, y, piece.z1);
        Vec3 c = new Vec3(piece.x1, y, piece.z0);
        Vec3 d = new Vec3(piece.x0, y, piece.z0);
        brush.face(a, b, c, d, left, bottom, right, top, color, color);
    }

    /** The ground within a square, in as few level pieces as it takes. */
    private static List<Ground> ground(Level level, Vec3 at, double reach) {
        List<Ground> pieces = new ArrayList<>();
        int left = Mth.floor(at.x - reach);
        int top = Mth.floor(at.z - reach);
        int wide = Mth.floor(at.x + reach) - left + 1;
        int deep = Mth.floor(at.z + reach) - top + 1;
        if (reach == 0) {
            return pieces;
        }
        double[] heights = new double[wide * deep];
        for (int z = 0; z < deep; z++) {
            for (int x = 0; x < wide; x++) {
                heights[z * wide + x] = Terrain.height(level, left + x + 0.5, top + z + 0.5, at.y);
            }
        }
        for (int z = 0; z < deep; z++) {
            for (int x = 0; x < wide; x++) {
                double height = heights[z * wide + x];
                if (Double.isNaN(height)) {
                    continue;
                }
                int right = x + 1;
                while (right < wide && heights[z * wide + right] == height) {
                    right++;
                }
                int bottom = z + 1;
                while (bottom < deep && level(heights, wide, x, right, bottom, height)) {
                    bottom++;
                }
                for (int j = z; j < bottom; j++) {
                    for (int i = x; i < right; i++) {
                        heights[j * wide + i] = Double.NaN;
                    }
                }
                pieces.add(
                        new Ground(
                                Math.max(at.x - reach, left + x),
                                Math.max(at.z - reach, top + z),
                                Math.min(at.x + reach, left + right),
                                Math.min(at.z + reach, top + bottom),
                                height));
            }
        }
        return pieces;
    }

    private static boolean level(
            double[] heights, int wide, int from, int to, int row, double height) {
        for (int x = from; x < to; x++) {
            if (heights[row * wide + x] != height) {
                return false;
            }
        }
        return true;
    }

    // The tear

    /** Where on the plane of the tear something is, in pixels from its middle. */
    private record Plane(Vec3 middle, Vec3 across, Vec3 along, Vec3 toward, double pixel) {
        void corner(Paint.Brush brush, double a, double b, double out, double u, double v, int c) {
            double x = a * pixel;
            double y = b * pixel;
            brush.corner(
                    middle.x + across.x * x + along.x * y + toward.x * out,
                    middle.y + across.y * x + along.y * y + toward.y * out,
                    middle.z + across.z * x + along.z * y + toward.z * out,
                    u,
                    v,
                    c);
        }

        Vec3 at(double a, double b, double out) {
            return middle.add(across.scale(a * pixel))
                    .add(along.scale(b * pixel))
                    .add(toward.scale(out));
        }
    }

    private static Plane plane(WoundLook look, Vec3 middle, Vec3 way, Vec3 camera) {
        double pixel = look.length() / USUAL / 16;
        double lean = -Math.toRadians(look.lean());
        Vec3 toward;
        Vec3 across;
        if (look.flat()) {
            toward = new Vec3(0, 1, 0);
            across = new Vec3(way.z, 0, -way.x);
        } else {
            Vec3 view = camera.subtract(middle);
            Vec3 flat = new Vec3(view.x, 0, view.z);
            double far = flat.length();
            flat = far < 0.01 ? way : flat.scale(1 / far);
            // From below it only leans over half as far as one has to look up.
            double pitch = Math.atan2(view.y, far) * 0.5;
            toward = flat.scale(Math.cos(pitch)).add(0, Math.sin(pitch), 0);
            across = new Vec3(flat.z, 0, -flat.x);
        }
        Vec3 up = toward.cross(across);
        Vec3 along = up.scale(Math.cos(lean)).add(across.scale(Math.sin(lean)));
        return new Plane(middle, across, along, toward, pixel);
    }

    private static void tear(
            Paint paint,
            Drawing drawing,
            Vec3 middle,
            Vec3 way,
            WoundPose pose,
            double age,
            double letsGo) {
        WoundLook look = drawing.look;
        double closing = pose.closing();
        Plane plane = plane(look, middle, way, paint.camera());
        embers(paint, drawing, plane, pose, age, letsGo);
        if (closing >= 1) {
            return;
        }
        double away = paint.camera().distanceTo(middle);
        int pieces = away < NEAR ? 3 : away < FAR ? 2 : 1;
        double breath = 1 + 0.03 * Math.sin(age * 0.35);
        double widest = look.width() / look.length() * USUAL * 8;
        double half = widest * pose.open() * breath;
        half = Mth.lerp(Paint.ease(closing, 0, NARROWS), half, Math.min(half, 8));
        double ends = HALF * (0.93 + 0.1 * pose.open());
        ends *= 1 - 0.14 * Paint.ease(closing, 0, NARROWS);
        double falls = (closing - NARROWS) / (1 - NARROWS);
        WoundLook.Colors colors = look.colors();
        int edge = WoundTextures.opaque(colors.edge());
        int light = WoundTextures.opaque(colors.light());
        int rim = WoundTextures.opaque(colors.rim());

        Paint.Brush plain = paint.solid(drawing.art.plain());
        // It is torn again and again beside itself.
        for (int i = 0; i < look.echoes(); i++) {
            int place = i / 2 + 1;
            double side = i % 2 == 0 ? place : -place;
            if (closing > 0.7 || pose.open() < 0.3 && place > 1) {
                continue;
            }
            double off = side * (half * 0.62 + (pose.open() < 0.3 ? 16 : 8));
            double scale = 1 - place * 0.13;
            int color =
                    WoundTextures.mix(
                            edge, WoundTextures.opaque(colors.echo()), 0.45 + 0.25 * place);
            // In the ground they lie beside it, only a little deeper.
            double out = look.flat() ? -0.01 * place : -0.55 * place * plane.pixel * 16;
            outline(plain, plane, drawing, half * scale, ends * scale, off, out, color, age, i + 1);
        }
        boolean open = half > RIM[3] * 1.4 && falls <= 0;
        int count = STEPS * pieces;
        for (int i = 0; i < count; i++) {
            double v0 = i * 2.0 / count - 1;
            double v1 = (i + 1) * 2.0 / count - 1;
            int step = i / pieces;
            double torn = WoundTextures.random(step, drawing.seed);
            if (falls > 0 && torn < falls) {
                // Piece by piece it is gone.
                continue;
            }
            for (int side = -1; side <= 1; side += 2) {
                double jag = jag(step, side, drawing.seed, age);
                double w0 = half * taper(v0) * jag;
                double w1 = half * taper(v1) * jag;
                if (falls > 0) {
                    int color = torn > 0.8 ? edge : torn > 0.55 ? light : rim;
                    band(plain, plane, side, w0, 0, w1, 0, v0 * ends, v1 * ends, 0.02, color);
                    continue;
                }
                for (int line = 0; line < 3; line++) {
                    // At first it is all light.
                    int color = line == 0 || !open ? edge : line == 1 ? light : rim;
                    double to = line == 2 && !open ? 1000 : RIM[line + 1];
                    band(
                            plain,
                            plane,
                            side,
                            Math.max(0, w0 - RIM[line]),
                            Math.max(0, w0 - to),
                            Math.max(0, w1 - RIM[line]),
                            Math.max(0, w1 - to),
                            v0 * ends,
                            v1 * ends,
                            0.02,
                            !open && line == 1 ? light : color);
                }
            }
        }
        if (open) {
            inside(paint, drawing, plane, half, ends, count, pieces, age);
        }
        flash(paint, drawing, plane, age);
    }

    /** How wide it is there, of its widest: pointed at both ends. */
    private static double taper(double v) {
        return Math.pow(Math.max(0, 1 - Math.abs(v)), 0.8);
    }

    /** Each step of the edge stands out more or less, and never for long. */
    private static double jag(int step, int side, int seed, double age) {
        double beat = age / 9 + WoundTextures.random(step, side + 3) * 4;
        int now = (int) Math.floor(beat);
        double from = WoundTextures.random(step + 31 * side, seed + now);
        double to = WoundTextures.random(step + 31 * side, seed + now + 1);
        return 0.74 + 0.26 * Mth.lerp(Paint.ease(beat - now, 0.55, 1), from, to);
    }

    /** A strip along one side, from the outer to the inner line. */
    private static void band(
            Paint.Brush brush,
            Plane plane,
            int side,
            double outer0,
            double inner0,
            double outer1,
            double inner1,
            double from,
            double to,
            double out,
            int color) {
        if (outer0 <= inner0 && outer1 <= inner1) {
            return;
        }
        plane.corner(brush, side * outer0, from, out, 0, 0, color);
        plane.corner(brush, side * inner0, from, out, 0, 0, color);
        plane.corner(brush, side * inner1, to, out, 0, 0, color);
        plane.corner(brush, side * outer1, to, out, 0, 0, color);
    }

    private static void outline(
            Paint.Brush brush,
            Plane plane,
            Drawing drawing,
            double half,
            double ends,
            double off,
            double out,
            int color,
            double age,
            int echo) {
        int count = STEPS * 3 / 2;
        int beat = (int) (age / 7 + echo * 0.37);
        for (int i = 0; i < count; i++) {
            double v0 = i * 2.0 / count - 1;
            double v1 = (i + 1) * 2.0 / count - 1;
            for (int side = -1; side <= 1; side += 2) {
                if (WoundTextures.random(i + beat * 53, echo * side) < 0.24) {
                    continue;
                }
                double jag = jag(i * 2 / 3, side, drawing.seed + echo * 7, age);
                double w0 = half * taper(v0) * jag;
                double w1 = half * taper(v1) * jag;
                double y0 = v0 * ends;
                double y1 = v1 * ends;
                plane.corner(brush, off + side * w0, y0, out, 0, 0, color);
                plane.corner(brush, off + side * (w0 - OUTLINE), y0, out, 0, 0, color);
                plane.corner(brush, off + side * (w1 - OUTLINE), y1, out, 0, 0, color);
                plane.corner(brush, off + side * w1, y1, out, 0, 0, color);
            }
        }
    }

    /** The first morning of the stars, and over it their arcs, which never stand still. */
    private static void inside(
            Paint paint,
            Drawing drawing,
            Plane plane,
            double half,
            double ends,
            int count,
            int pieces,
            double age) {
        for (int layer = 0; layer < 3; layer++) {
            Paint.Brush brush =
                    paint.solid(layer == 0 ? drawing.art.inside() : drawing.art.arcs()[layer - 1]);
            double turn = layer == 0 ? 0 : (layer == 1 ? 1 : -0.6) * age * 0.02 + drawing.seed;
            double cos = Math.cos(turn);
            double sin = Math.sin(turn);
            for (int i = 0; i < count; i++) {
                double v0 = i * 2.0 / count - 1;
                double v1 = (i + 1) * 2.0 / count - 1;
                int step = i / pieces;
                double left = jag(step, -1, drawing.seed, age) * half;
                double right = jag(step, 1, drawing.seed, age) * half;
                double left0 = -Math.max(0, left * taper(v0) - RIM[3]);
                double left1 = -Math.max(0, left * taper(v1) - RIM[3]);
                double right0 = Math.max(0, right * taper(v0) - RIM[3]);
                double right1 = Math.max(0, right * taper(v1) - RIM[3]);
                double out = 0.005 * layer;
                // In two halves, because it is deepest in the middle.
                int middle = layer == 0 ? DEEPER : -1;
                seen(brush, plane, layer, cos, sin, left0, v0 * ends, out, -1);
                seen(brush, plane, layer, cos, sin, 0, v0 * ends, out, middle);
                seen(brush, plane, layer, cos, sin, 0, v1 * ends, out, middle);
                seen(brush, plane, layer, cos, sin, left1, v1 * ends, out, -1);
                seen(brush, plane, layer, cos, sin, 0, v0 * ends, out, middle);
                seen(brush, plane, layer, cos, sin, right0, v0 * ends, out, -1);
                seen(brush, plane, layer, cos, sin, right1, v1 * ends, out, -1);
                seen(brush, plane, layer, cos, sin, 0, v1 * ends, out, middle);
            }
        }
    }

    /** One corner of what is seen through it: the clouds stand still, the arcs turn. */
    private static void seen(
            Paint.Brush brush,
            Plane plane,
            int layer,
            double cos,
            double sin,
            double x,
            double y,
            double out,
            int color) {
        double u = x / WoundTextures.INSIDE_WIDTH + 0.5;
        double v = 0.5 - y / WoundTextures.INSIDE_HEIGHT;
        if (layer > 0) {
            double dx = x - WoundTextures.ARC_X;
            double dy = y - WoundTextures.ARC_Y;
            u = (dx * cos - dy * sin) / WoundTextures.ARCS + 0.5;
            v = 0.5 - (dx * sin + dy * cos) / WoundTextures.ARCS;
        }
        plane.corner(brush, x, y, out, u, v, color);
    }

    /** The very first sign: a star of four rays, wider than the tear is long. */
    private static void flash(Paint paint, Drawing drawing, Plane plane, double age) {
        double size = Paint.ease(age, -1, 1.5) * (1 - Paint.ease(age, 4, 11)) * 75;
        if (size < 1) {
            return;
        }
        Paint.Brush brush = paint.solid(drawing.art.flash());
        double out = 0.1;
        plane.corner(brush, -size, -size, out, 0, 1, -1);
        plane.corner(brush, size, -size, out, 1, 1, -1);
        plane.corner(brush, size, size, out, 1, 0, -1);
        plane.corner(brush, -size, size, out, 0, 0, -1);
    }

    // Embers

    private static void embers(
            Paint paint, Drawing drawing, Plane plane, WoundPose pose, double age, double letsGo) {
        WoundLook.Colors colors = drawing.look.colors();
        int[] tones = {
            WoundTextures.opaque(colors.edge()),
            WoundTextures.opaque(colors.light()),
            WoundTextures.opaque(colors.rim())
        };
        Paint.Brush brush = paint.solid(drawing.art.plain());
        double half = drawing.look.width() / drawing.look.length() * HALF * pose.open();
        double pixel = plane.pixel;
        if (pose.closing() == 0 && age > 4) {
            // They come off the edge, drift away and go out.
            for (int i = 0; i < FLOATING; i++) {
                double life = age / FLOATS_FOR + WoundTextures.random(i, 17);
                int turn = (int) Math.floor(life);
                double done = life - turn;
                int own = i + turn * 97;
                double v = WoundTextures.random(own, 1) * 1.8 - 0.9;
                int side = WoundTextures.random(own, 2) < 0.5 ? -1 : 1;
                double a = side * (half * taper(v) + done * 26 * WoundTextures.random(own, 3));
                Vec3 at =
                        plane.at(a, v * HALF, 0.15 + done * 0.6)
                                .add(0, (0.4 - done) * done * 40 * pixel, 0);
                ember(
                        brush,
                        plane,
                        at,
                        (2.4 - 1.8 * done) * pixel,
                        tones[done < 0.3 ? 0 : done < 0.7 ? 1 : 2]);
            }
        }
        if (pose.closing() > 0) {
            // Each piece that is gone falls as an ember.
            double closed = WoundPose.closesAt(drawing.look, drawing.stays, letsGo);
            int count = STEPS * 2;
            for (int i = 0; i < count; i++) {
                double torn = WoundTextures.random(i / 2, drawing.seed);
                double since =
                        age - closed - (NARROWS + (1 - NARROWS) * torn) * drawing.look.closeTicks();
                double life = WoundLook.EMBER_TICKS * (0.6 + 0.4 * WoundTextures.random(i, 4));
                if (since < 0 || since > life) {
                    continue;
                }
                double v = (i + 0.5) / count * 2 - 1;
                Vec3 at =
                        plane.at(
                                        (WoundTextures.random(i, 5) - 0.5) * (12 + since * 3.4),
                                        v * HALF * 0.9,
                                        (WoundTextures.random(i, 6) - 0.5) * since * 0.1)
                                .add(0, 0.05 * since - GRAVITY * 0.5 * since * since, 0);
                double done = since / life;
                ember(
                        brush,
                        plane,
                        at,
                        (3.2 - 2.4 * done) * pixel,
                        tones[done < 0.35 ? 0 : done < 0.75 ? 1 : 2]);
            }
        }
        double since = age - drawing.look.warnTicks();
        if (since > 0
                && since < 18
                && letsGo > drawing.look.warnTicks()
                && drawing.look.ring().radius() > 0) {
            shards(brush, drawing, plane, since, tones);
        }
    }

    /** What the blow throws up from the ground. */
    private static void shards(
            Paint.Brush brush, Drawing drawing, Plane plane, double since, int[] tones) {
        double size = drawing.look.fist().size();
        for (int i = 0; i < SHARDS; i++) {
            double life = 9 + 9 * WoundTextures.random(i, 11);
            if (since > life) {
                continue;
            }
            double angle = Math.PI * 2 * (i + WoundTextures.random(i, 12)) / SHARDS;
            double speed = (0.12 + 0.16 * WoundTextures.random(i, 13)) * Math.sqrt(size);
            double out = size * 0.7 + speed * since;
            double up = (0.14 + 0.22 * WoundTextures.random(i, 14)) * Math.sqrt(size) * since;
            double y = up - GRAVITY * 0.5 * since * since;
            Vec3 at =
                    drawing.ground.add(
                            Math.cos(angle) * out, Math.max(0.05, y), Math.sin(angle) * out);
            double done = since / life;
            ember(
                    brush,
                    plane,
                    at,
                    size * (0.11 - 0.08 * done),
                    tones[done < 0.4 ? 0 : done < 0.75 ? 1 : 2]);
        }
    }

    private static void ember(Paint.Brush brush, Plane plane, Vec3 at, double half, int color) {
        Vec3 a = plane.across.scale(half);
        Vec3 b = plane.toward.cross(plane.across).scale(half);
        brush.face(
                at.subtract(a).subtract(b),
                at.add(a).subtract(b),
                at.add(a).add(b),
                at.subtract(a).add(b),
                0,
                0,
                1,
                1,
                color,
                color);
    }

    // The fist

    private static void fist(
            Paint paint,
            AttackEffect effect,
            Drawing drawing,
            Vec3 at,
            Vec3 middle,
            Vec3 way,
            WoundPose pose,
            double age,
            double partialTick) {
        WoundLook look = drawing.look;
        Vec3 whole = whole(look, at, middle);
        Vec3 under = under(look, whole, way);
        double raise = Math.toRadians(pose.raise());
        double bend = pose.bend();
        if (effect.stage() > 0 && effect.stage() < Wounds.LETS_GO) {
            // A hit makes it flinch.
            double since = effect.stageAge() + partialTick;
            double flinch = Math.exp(-since / 5) * Math.sin(since * 0.9);
            raise += 0.09 * flinch;
            bend += 24 * flinch;
        }
        Vec3 arm = raised(whole, under, raise);
        FistModel.get()
                .paint(
                        paint,
                        drawing.skin,
                        drawing.left,
                        middle,
                        arm,
                        across(under, arm),
                        look.fist().size(),
                        whole.length() * pose.reach(),
                        pose,
                        bend,
                        age,
                        brightness(effect.level(), at, (float) partialTick),
                        look.colors().light());
    }

    /** From where it comes out to where it strikes. */
    private static Vec3 whole(WoundLook look, Vec3 at, Vec3 middle) {
        return look.flat() ? new Vec3(0, look.height(), 0) : at.subtract(middle);
    }

    /** Where its palm looks: under it, or before it if it stands upright. */
    private static Vec3 under(WoundLook look, Vec3 whole, Vec3 way) {
        return across(look.flat() ? way : new Vec3(0, -1, 0), whole.normalize());
    }

    /** Which way the arm points, lifted so far in radians. */
    private static Vec3 raised(Vec3 whole, Vec3 under, double raise) {
        return whole.normalize().scale(Math.cos(raise)).subtract(under.scale(Math.sin(raise)));
    }

    /**
     * The light of the blow, left where the fist really was: thin sheets that stand out from its
     * knuckles all round, each of them torn in its own way.
     */
    private static void trail(
            Paint paint, Drawing drawing, Vec3 at, Vec3 middle, Vec3 way, double age) {
        WoundLook look = drawing.look;
        double hit = look.warnTicks();
        if (Math.abs(age - hit) > TRAIL) {
            return;
        }
        Vec3 whole = whole(look, at, middle);
        Vec3 under = under(look, whole, way);
        double size = look.fist().size();
        for (int i = 0; i < FINS; i++) {
            int fin = i;
            double angle = Math.PI * 2 * (i + 0.5) / FINS;
            paint.trail(
                    TRAIL_STYLE,
                    age,
                    hit,
                    time -> {
                        WoundPose pose = WoundPose.at(look, drawing.stays, time, 1.0E6, 0);
                        Vec3 arm = raised(whole, under, Math.toRadians(pose.raise()));
                        Vec3 one = across(under, arm);
                        Vec3 out =
                                one.scale(Math.cos(angle))
                                        .add(arm.cross(one).scale(Math.sin(angle)));
                        Vec3 knuckles =
                                middle.add(arm.scale(whole.length() * pose.reach() - size * 0.45));
                        double wild =
                                0.62
                                        + 0.2 * Math.sin(time * 5.3 + fin * 2.1 + drawing.seed)
                                        + 0.1 * Math.sin(time * 11.7 + fin * 4.7);
                        return new BossTrails.Edge(
                                knuckles.add(out.scale(size * 0.12)),
                                knuckles.add(out.scale(size * wild)));
                    });
        }
    }

    /** What crumbles from a hand that hangs there, and flies off where it is hit. */
    private static void dust(
            Paint paint,
            AttackEffect effect,
            Drawing drawing,
            Vec3 foot,
            WoundPose pose,
            double age,
            double partialTick) {
        WoundLook look = drawing.look;
        double since = age - look.warnTicks();
        if (!look.fist().opens() || since < 6) {
            return;
        }
        WoundLook.Colors colors = look.colors();
        int pale = WoundTextures.mix(-1, WoundTextures.opaque(colors.echo()), 0.45);
        int dull =
                WoundTextures.mix(
                        WoundTextures.opaque(colors.echo()),
                        WoundTextures.opaque(colors.deep()),
                        0.35);
        double size = look.fist().size();
        double high = look.height() * pose.reach();
        Paint.Brush brush = paint.solid(drawing.art.plain());
        for (int i = 0; i < CRUMBS; i++) {
            double life = since / CRUMBLES_FOR + WoundTextures.random(i, 21);
            int turn = (int) Math.floor(life);
            double done = life - turn;
            int own = i + turn * 61;
            // Only what broke off while it hung there.
            if (since - done * CRUMBLES_FOR < 8 || WoundTextures.random(own, 26) < pose.power()) {
                continue;
            }
            double angle = Math.PI * 2 * WoundTextures.random(own, 22);
            double out = size * (0.45 + 0.5 * WoundTextures.random(own, 23)) * (1 + 0.3 * done);
            double fallen = done * CRUMBLES_FOR;
            double y =
                    high * (0.45 + 0.52 * WoundTextures.random(own, 24))
                            - GRAVITY * 0.35 * fallen * fallen;
            if (y > 0.05) {
                brush.sprite(
                        foot.add(Math.cos(angle) * out, y, Math.sin(angle) * out),
                        size * (0.035 + 0.045 * WoundTextures.random(own, 25)) * (1 - 0.4 * done),
                        i % 3 == 0 ? pale : dull);
            }
        }
        double struck = effect.stageAge() + partialTick;
        if (effect.stage() > 0 && effect.stage() < Wounds.LETS_GO && struck < CHIPS_FOR) {
            for (int i = 0; i < CHIPS; i++) {
                int own = i + effect.stage() * 43;
                double angle = Math.PI * 2 * WoundTextures.random(own, 31);
                double out = size * 0.6 + struck * (0.08 + 0.16 * WoundTextures.random(own, 32));
                double y =
                        0.8
                                + 3 * WoundTextures.random(own, 33)
                                + struck * (0.05 + 0.2 * WoundTextures.random(own, 34))
                                - GRAVITY * struck * struck;
                if (y > 0.05) {
                    brush.sprite(
                            foot.add(Math.cos(angle) * out, y, Math.sin(angle) * out),
                            size * 0.075 * (1 - struck / CHIPS_FOR),
                            i % 2 == 0 ? pale : WoundTextures.opaque(colors.light()));
                }
            }
        }
    }

    /** What of a direction is across another one. */
    private static Vec3 across(Vec3 direction, Vec3 other) {
        return direction.subtract(other.scale(direction.dot(other))).normalize();
    }

    /** Never quite dark: it stands in the light of its own Wound. */
    private static double brightness(Level level, Vec3 at, float partialTick) {
        BlockPos pos = BlockPos.containing(at.x, at.y + 1, at.z);
        double sky =
                level.getBrightness(LightLayer.SKY, pos)
                        / 15.0
                        * (level instanceof ClientLevel here ? here.getSkyDarken(partialTick) : 1);
        return Math.max(0.78, Math.max(sky, level.getBrightness(LightLayer.BLOCK, pos) / 15.0));
    }
}
