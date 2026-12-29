package io.github.virtuouz.slop.core.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.impl.fx.FlameField;
import io.github.virtuouz.slop.core.impl.fx.FlamePlan;
import io.github.virtuouz.slop.core.impl.fx.Lens;
import io.github.virtuouz.slop.core.impl.fx.Noise;
import io.github.virtuouz.slop.core.impl.fx.PlumeField;
import io.github.virtuouz.slop.core.impl.fx.Trail;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Vector3f;

/**
 * Draws a {@code slop_core:flame_sheet}. The fire itself is a {@link FlameField}, painted anew into
 * a small texture; here it is laid on a sheet that trails behind what holds it, bends upward and
 * draws in where blocks are in the way.
 */
final class FlameSheetLayer implements FxLayer {
    private static final int ROWS = 6;
    private static final int RAYS = 5;
    private static final AtomicInteger SEEDS = new AtomicInteger(7);

    private final FlamePlan plan;
    private final FlameField[] fields;
    private final PlumeField[] plumes;
    private final FlamePictures.Picture[] pictures;
    // Ticks since each sheet's fire was last worked out.
    private final int[] due;
    private final int[] cover;
    private final int[] light;
    private final Trail<Frame> trail = Frame.trail();
    private final int folds;
    private final float[] fold;
    private final float[] foldBefore;
    // Something of its own for each plume, 0 to 1.
    private final float[] own;
    private int[] all = new int[0];
    private int[] allLight = new int[0];
    private int[] body = new int[0];
    private int ticks;

    FlameSheetLayer(FlamePlan plan) {
        this.plan = plan;
        // Plumes are one picture with a flame of its own for each, side by side.
        int sheets = plan.plumes() > 0 ? 1 : plan.sheets();
        fields = new FlameField[plan.plumes() > 0 ? 0 : sheets];
        plumes = new PlumeField[plan.plumes()];
        for (int k = 0; k < plumes.length; k++) {
            plumes[k] = new PlumeField(plan.wide(), plan.high(), SEEDS.getAndAdd(7919));
        }
        pictures = new FlamePictures.Picture[sheets];
        due = new int[sheets];
        for (int k = 0; k < fields.length; k++) {
            fields[k] = new FlameField(plan.wide(), plan.high(), SEEDS.getAndAdd(7919));
        }
        // The first picture is painted whatever the budget says.
        java.util.Arrays.fill(due, -1);
        folds = Math.max(RAYS, plan.plumes());
        fold = new float[folds];
        foldBefore = new float[folds];
        own = new float[Math.max(1, plan.plumes())];
        for (int i = 0; i < own.length; i++) {
            own[i] = (SEEDS.get() * 31 + i * 977 & 1023) / 1024F;
        }
        cover = new int[plan.wide() * plan.high()];
        light = new int[plan.wide() * plan.high()];
        java.util.Arrays.fill(fold, 1);
        java.util.Arrays.fill(foldBefore, 1);
    }

    @Override
    public void tick(FxDraw d) {
        trail.tick(d.at, Math.round(d.time));
        for (int k = 0; k < due.length; k++) {
            if (due[k] >= 0) {
                due[k]++;
            }
        }
        System.arraycopy(fold, 0, foldBefore, 0, folds);
        if (plan.fold() && d.level < 2 && ticks++ % 2 == 0) {
            feel(d);
        }
    }

    /** How far the fire can reach before it meets a block, along a few lines. */
    private void feel(FxDraw d) {
        float inner = plan.inner().at(d.in), outer = plan.outer().at(d.in);
        float from = plan.from().at(d.in), to = plan.to().at(d.in);
        float back = -plan.apart() * (plan.sheets() - 1) / 2;
        for (int s = 0; s < folds; s++) {
            float share = (s + 0.5F) / folds;
            Vec3 root = d.at.point(local(from, to, share, inner, back));
            Vec3 tip = d.at.point(local(from, to, share, outer, back));
            var hit =
                    d.world.clip(
                            new ClipContext(
                                    root,
                                    tip,
                                    ClipContext.Block.COLLIDER,
                                    ClipContext.Fluid.NONE,
                                    CollisionContext.empty()));
            float free = 1;
            if (hit.getType() != HitResult.Type.MISS) {
                free =
                        (float)
                                (hit.getLocation().distanceTo(root)
                                        / Math.max(0.01, tip.distanceTo(root)));
            }
            fold[s] += (Math.clamp(free, 0.15F, 1) - fold[s]) * 0.3F;
        }
    }

    private float foldAt(float share, float partialTick) {
        float x = Math.clamp(share * folds - 0.5F, 0, folds - 1);
        int i = Math.min((int) x, folds - 2);
        float f = x - i;
        float before = foldBefore[i] + (foldBefore[i + 1] - foldBefore[i]) * f;
        float now = fold[i] + (fold[i + 1] - fold[i]) * f;
        return before + (now - before) * partialTick;
    }

    /** A point of the sheet in its own directions: so far along it and so far from the root. */
    private Vector3f local(float from, float to, float share, float far, float back) {
        float along = from + (to - from) * share;
        if (plan.wall()) {
            return new Vector3f(along, far, back);
        }
        double angle = Math.toRadians(along);
        return new Vector3f((float) Math.sin(angle) * far, (float) Math.cos(angle) * far, back);
    }

    /** Where a part hangs that follows so many ticks late. */
    private Frame ago(FxDraw d, float ticks) {
        return trail.late(d.at, d.partialTick, ticks, plan.sway());
    }

    private FlameField.Paint colors(FxDraw d) {
        return new FlameField.Paint(
                plan.inside().colorAt(d.in),
                plan.insideTip().colorAt(d.in),
                plan.insideAlpha().at(d.in),
                plan.edge().colorAt(d.in),
                plan.edgeHot().colorAt(d.in),
                plan.glow().at(d.in),
                plan.seams());
    }

    /**
     * All plumes into the one picture: their heat side by side, then their bodies; their light
     * beside the heat.
     */
    private void paintPlumes(FxDraw d) {
        long began = System.nanoTime();
        int steps = Math.max(1, due[0]);
        int wide = plan.wide(), high = plan.high(), count = plumes.length, row = wide * count * 2;
        if (all.length != row * high) {
            all = new int[row * high];
            allLight = new int[row * high];
            body = new int[wide * high];
        }
        PlumeField.Paint colors =
                new PlumeField.Paint(
                        plan.inside().colorAt(d.in),
                        plan.insideTip().colorAt(d.in),
                        plan.edge().colorAt(d.in),
                        plan.edgeHot().colorAt(d.in),
                        plan.glow().at(d.in));
        float speed = plan.speed().at(d.in) * steps, ragged = plan.ragged().at(d.in);
        for (int i = 0; i < count; i++) {
            plumes[i].step(speed, plan.churn() * steps, plan.grainOut(), ragged);
            plumes[i].paint(colors, cover, body, light);
            for (int y = 0; y < high; y++) {
                System.arraycopy(cover, y * wide, all, y * row + i * wide, wide);
                System.arraycopy(body, y * wide, all, y * row + (count + i) * wide, wide);
                System.arraycopy(light, y * wide, allLight, y * row + i * wide, wide);
            }
        }
        pictures[0].paint(all, allLight);
        due[0] = 0;
        FxStats.paintNanos += System.nanoTime() - began;
    }

    private void paint(FxDraw d, int k) {
        long began = System.nanoTime();
        int steps = Math.max(1, due[k]);
        fields[k].step(
                plan.speed().at(d.in) * steps,
                plan.churn() * steps,
                plan.grainAlong(),
                plan.grainOut(),
                plan.ragged().at(d.in),
                plan.tongues(),
                plan.curl(),
                plan.wall()
                        ? 1
                        : Math.clamp(
                                plan.inner().at(d.in) / Math.max(0.01F, plan.outer().at(d.in)),
                                0.05F,
                                1),
                plan.wall() ? 0 : 0.07F);
        fields[k].paint(colors(d), cover, light);
        pictures[k].paint(cover, light);
        due[k] = 0;
        FxStats.paintNanos += System.nanoTime() - began;
    }

    @Override
    public void draw(FxDraw d) {
        float alpha = plan.alpha().at(d.in) * d.alpha;
        if (alpha < 0.004F) {
            return;
        }
        if (plan.plumes() > 0) {
            plumes(d, alpha);
            return;
        }
        int sheets = d.level >= 2 ? 1 : plan.sheets();
        float inner = plan.inner().at(d.in), outer = plan.outer().at(d.in);
        float from = plan.from().at(d.in), to = plan.to().at(d.in);
        int columns = Math.max(4, plan.pieces() >> d.level);
        Vector3f forward = d.at.turn().transform(new Vector3f(0, 0, 1));
        Vec3 toEye = d.eye.subtract(d.at.at());
        boolean front = toEye.x * forward.x + toEye.y * forward.y + toEye.z * forward.z > 0;
        Vec3[] grid = new Vec3[(columns + 1) * (ROWS + 1)];
        // The farthest first, so that the nearer paints over it.
        for (int n = 0; n < sheets; n++) {
            int k = front ? sheets - 1 - n : n;
            if (pictures[k] == null) {
                pictures[k] = FlamePictures.lend(plan.wide(), plan.high());
            }
            // Far off the fire is worked out less often, and each step is longer.
            if (due[k] < 0 || due[k] >= 1 << d.level && FlamePictures.mayPaint()) {
                paint(d, k);
            }
            float back = -plan.apart() * k;
            // The ones behind are a little larger and stand a little askew, so that they show.
            float larger = 1 + 0.07F * k;
            float askew = (k % 2 == 0 ? 1 : -1) * 2.5F * k;
            for (int j = 0; j <= ROWS; j++) {
                float out = j / (float) ROWS;
                Frame frame =
                        ago(d, plan.lag() * (float) Math.pow(out, 1.3F) * (1 + 0.25F * k))
                                .facing(d.eye, plan.face());
                Lens lens = plan.depth() > 0 ? frame.lens(d.eye, plan.depth(), inner) : null;
                for (int i = 0; i <= columns; i++) {
                    float share = i / (float) columns;
                    float far =
                            inner + (outer * larger - inner) * out * foldAt(share, d.partialTick);
                    Vector3f p = local(from + askew, to + askew, share, far, back);
                    p.z -= plan.sweep() * out * out * (1 + 0.5F * k);
                    if (lens != null) p = lens.rim(p.x, p.y, inner, p.z);
                    grid[i + j * (columns + 1)] = frame.point(p).add(0, plan.rise() * out * out, 0);
                }
            }
            float wide = plan.wide(), high = plan.high();
            VertexConsumer out = d.cover(pictures[k].id);
            for (int pass = 0; pass < 2; pass++) {
                if (pass == 1) {
                    out = d.light(pictures[k].id);
                }
                float shift = pass * 0.5F;
                for (int j = 0; j < ROWS; j++) {
                    float v0 = (0.5F + j / (float) ROWS * (high - 1)) / high;
                    float v1 = (0.5F + (j + 1) / (float) ROWS * (high - 1)) / high;
                    for (int i = 0; i < columns; i++) {
                        float u0 = shift + (0.5F + i / (float) columns * (wide - 1)) / (2 * wide);
                        float u1 =
                                shift
                                        + (0.5F + (i + 1) / (float) columns * (wide - 1))
                                                / (2 * wide);
                        Vec3 a = grid[i + j * (columns + 1)];
                        Vec3 b = grid[i + 1 + j * (columns + 1)];
                        Vec3 c = grid[i + 1 + (j + 1) * (columns + 1)];
                        Vec3 e = grid[i + (j + 1) * (columns + 1)];
                        quad(d, out, pass, a, b, c, e, u0, u1, v0, v1, alpha);
                    }
                }
            }
        }
    }

    /**
     * Each plume is a strip of its own from the root outward: bowed one way and curled the other at
     * its tip, swept back and trailing by itself, so that the wing has depth from every side. First
     * the heat of all, then their light, then their dark bodies: so the rim of one never shows on
     * another.
     */
    private void plumes(FxDraw d, float alpha) {
        int count = plan.plumes(), wide = plan.wide(), high = plan.high();
        if (pictures[0] == null) {
            pictures[0] = FlamePictures.lend(wide * count * 2, high);
        }
        if (due[0] < 0 || due[0] >= 1 << d.level && FlamePictures.mayPaint()) {
            paintPlumes(d);
        }
        float inner = plan.inner().at(d.in), outer = plan.outer().at(d.in);
        float from = plan.from().at(d.in), to = plan.to().at(d.in);
        int rows = d.level == 0 ? 16 : 8;
        Vector3f forward = d.at.turn().transform(new Vector3f(0, 0, 1));
        Vec3 toEye = d.eye.subtract(d.at.at());
        boolean front = toEye.x * forward.x + toEye.y * forward.y + toEye.z * forward.z > 0;
        // The hot side of each is the one towards the top of the fan.
        boolean mirrored = to < from;
        Vec3[][] left = new Vec3[count][rows + 1], right = new Vec3[count][rows + 1];
        Vec3[][] middle = new Vec3[count][rows + 1];
        for (int i = 0; i < count; i++) {
            int depth = i * 2 % 3;
            float share = (i + 0.5F) / count;
            double angle = Math.toRadians(from + (to - from) * share);
            float sin = (float) Math.sin(angle), cos = (float) Math.cos(angle);
            float longest =
                    plan.lengths().length > 0
                            ? plan.lengths()[i]
                            : 1
                                    - plan.tongues()
                                            * (0.55F * Math.abs(share - 0.45F) * 2
                                                    + 0.45F * own[i]);
            // It breathes: longer and shorter, each at its own pace.
            float breath = 0.94F + 0.12F * Noise.at(d.time * 0.031F + own[i] * 91, i * 1.9F);
            float length = (outer - inner) * longest * breath * foldAt(share, d.partialTick);
            float back = -plan.apart() * depth;
            // A slow swaying, each by itself: the air is never still around a fire.
            float sway =
                    0.5F
                            * plan.broad()
                            * (Noise.at(d.time * 0.021F + own[i] * 37, i * 3.7F) - 0.5F);
            // With a list each plume has its own curl, and bows the other way: an S.
            float turned = plan.curls().length > 0 ? plan.curls()[i] : 0.75F + 0.5F * own[i];
            float curl = plan.curl() * turned + sway;
            float bow =
                    plan.bow()
                            * (plan.curls().length > 0
                                    ? Math.clamp(turned * 1.5F, -1, 1)
                                    : 0.8F + 0.4F * own[i]);
            // Each trails by itself, so a turn of hers makes them whip after one another.
            float late = plan.lag() * (0.94F + 0.12F * own[i]) * (1 + 0.05F * depth);
            float hook = Math.min(Math.abs(curl) * 1.35F, Math.abs(length) * 0.60F);
            for (int j = 0; j <= rows; j++) {
                float t = j / (float) rows;
                Frame frame = ago(d, late * (float) Math.pow(t, 1.3F)).facing(d.eye, plan.face());
                // Turn back along the radius as the curl tightens.
                float far = inner + length * t - hook * t * t * t * t * t;
                float aside = bow * 6.75F * t * (1 - t) * (1 - t) + curl * t * t * t;
                float x = sin * far + cos * aside, y = cos * far - sin * aside;
                float z = back * t - plan.sweep() * t * t * (0.6F + 0.4F * depth + 0.5F * own[i]);
                middle[i][j] = frame.point(x, y, z).add(0, plan.rise() * t * t * t * t, 0);
            }
            // Round the corners between tick samples without moving either end.
            Vec3 previous = middle[i][0];
            for (int j = 1; j < rows; j++) {
                Vec3 here = middle[i][j];
                middle[i][j] = here.lerp(previous.lerp(middle[i][j + 1], 0.5), 0.5);
                previous = here;
            }
            // Give the path thickness even when seen end on. Only the cross section
            // turns to the eye, so a turn never moves a plume off its trail.
            for (int j = 0; j <= rows; j++) {
                Vec3 center = middle[i][j];
                Vec3 tangent =
                        middle[i][Math.min(rows, j + 1)].subtract(middle[i][Math.max(0, j - 1)]);
                Vec3 across = tangent.cross(d.eye.subtract(center)).normalize();
                Vec3 radius = across.scale((mirrored ? -0.5 : 0.5) * plan.broad());
                left[i][j] = center.subtract(radius);
                right[i][j] = center.add(radius);
            }
        }
        float whole = 4F * wide * count;
        for (int pass = 0; pass < 3; pass++) {
            VertexConsumer out = pass == 1 ? d.light(pictures[0].id) : d.cover(pictures[0].id);
            // Heat in the first columns, bodies after them; light in the other half.
            float first = pass == 0 ? 0 : pass == 1 ? 2 * count * wide : count * wide;
            // The farthest first, so that the nearer paints over it.
            for (int n = 0; n < 3; n++) {
                for (int i = 0; i < count; i++) {
                    if (i * 2 % 3 != (front ? 2 - n : n)) {
                        continue;
                    }
                    float u0 = (first + i * wide + 0.5F) / whole;
                    float u2 = (first + (i + 1) * wide - 0.5F) / whole;
                    float u1 = (u0 + u2) / 2;
                    for (int j = 0; j < rows; j++) {
                        float v0 = (0.5F + j / (float) rows * (high - 1)) / high;
                        float v1 = (0.5F + (j + 1) / (float) rows * (high - 1)) / high;
                        quad(
                                d,
                                out,
                                pass == 1 ? 1 : 0,
                                left[i][j],
                                middle[i][j],
                                middle[i][j + 1],
                                left[i][j + 1],
                                u0,
                                u1,
                                v0,
                                v1,
                                alpha);
                        quad(
                                d,
                                out,
                                pass == 1 ? 1 : 0,
                                middle[i][j],
                                right[i][j],
                                right[i][j + 1],
                                middle[i][j + 1],
                                u1,
                                u2,
                                v0,
                                v1,
                                alpha);
                    }
                }
            }
        }
    }

    private static void quad(
            FxDraw d,
            VertexConsumer out,
            int pass,
            Vec3 a,
            Vec3 b,
            Vec3 c,
            Vec3 e,
            float u0,
            float u1,
            float v0,
            float v1,
            float alpha) {
        if (pass == 0) {
            d.cover(out, a, 0xffffff, alpha, u0, v0);
            d.cover(out, b, 0xffffff, alpha, u1, v0);
            d.cover(out, c, 0xffffff, alpha, u1, v1);
            d.cover(out, e, 0xffffff, alpha, u0, v1);
        } else {
            d.light(out, a, 0xffffff, alpha, u0, v0);
            d.light(out, b, 0xffffff, alpha, u1, v0);
            d.light(out, c, 0xffffff, alpha, u1, v1);
            d.light(out, e, 0xffffff, alpha, u0, v1);
            d.light(out, e, 0xffffff, alpha, u0, v1);
            d.light(out, c, 0xffffff, alpha, u1, v1);
            d.light(out, b, 0xffffff, alpha, u1, v0);
            d.light(out, a, 0xffffff, alpha, u0, v0);
        }
    }

    @Override
    public void close() {
        for (int k = 0; k < pictures.length; k++) {
            if (pictures[k] != null) {
                FlamePictures.giveBack(pictures[k]);
                pictures[k] = null;
            }
        }
    }
}
