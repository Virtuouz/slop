package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.client.fx.Frame;
import io.github.virtuouz.slop.core.client.fx.FxDraw;
import io.github.virtuouz.slop.core.client.fx.FxLayer;
import io.github.virtuouz.slop.testbed.TrailSweep.Edge;
import io.github.virtuouz.slop.testbed.TrailSweep.Sample;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** A cue on a stage clock. All distances in blocks, times in ticks. */
record TrialRibbon(
        double from,
        double until,
        double life,
        double width,
        int color,
        List<Band> bands,
        DoubleFunction<Edge> path)
        implements FxLayer {
    enum Paint {
        SOLID,
        GRAIN,
        LIGHT
    }

    /** Across the edge from tip to grip. Fade is an exponent on remaining life. */
    record Band(
            Paint paint,
            String color,
            double outer,
            double inner,
            double alpha,
            double innerAlpha,
            double fade,
            double hollow,
            double duration) {}

    @Override
    public void draw(FxDraw d) {
        var samples =
                TrailSweep.sample(Math.max(from, d.time - life), Math.min(until, d.time), path);
        if (samples.isEmpty()) return;
        for (Band band : bands) {
            Ink ink =
                    new Ink(
                            d,
                            band.paint,
                            band.color.equals("cue") ? color : Integer.parseInt(band.color, 16));
            Section last = null;
            for (Sample sample : samples) {
                double age = (d.time - sample.time()) / (life * band.duration);
                // Taper the launch and release where a reversing edge can fold over itself.
                double ends = Math.min(sample.time() - from, until - sample.time());
                double envelope = Math.min(1, ends / Math.min(.95, (until - from) * .3));
                double k = Math.pow(Math.max(0, 1 - age), band.fade) * envelope;
                double scale = width * (1 - Math.min(1, age) * band.hollow) * envelope;
                Section next =
                        new Section(
                                sample.edge().point(scale * band.outer),
                                sample.edge().point(scale * band.inner),
                                band.alpha * k,
                                band.innerAlpha * k,
                                (float) ((sample.time() - from) / (until - from)));
                if (last != null && age < 1) ink.join(last, next);
                last = next;
            }
        }
    }

    /** A stationary stroke in the local XY plane. Its broken ends recede at different rates. */
    record Slash(
            double from,
            double life,
            Frame plane,
            double length,
            double bend,
            double width,
            int color)
            implements FxLayer {
        @Override
        public void draw(FxDraw d) {
            double age = (d.time - from) / life;
            if (age < 0 || age >= 1) return;
            double tear = Math.clamp((age - .36) / .64, 0, 1);
            double thick = Math.min(1, .025 + age * 4) * (1 - tear);
            // Two soft shoulders around the stroke, left behind as the scratches part.
            Ink halo = new Ink(d, Paint.LIGHT, color);
            for (int side : new int[] {-1, 1}) {
                Section last = null;
                for (int i = 0; i <= 128; i++) {
                    double u = i / 128.;
                    double profile = Math.sin(Math.PI * u);
                    float x = (float) (length * (u - .5));
                    float y = (float) (bend * 4 * u * (1 - u));
                    float edge = (float) (side * width * profile * thick);
                    Section next =
                            new Section(
                                    plane.point(x, y + edge * .25F, 0),
                                    plane.point(x, y + edge * 1.32F, 0),
                                    .42 * thick * profile,
                                    0,
                                    (float) u);
                    if (last != null) halo.join(last, next);
                    last = next;
                }
            }
            Ink ink = new Ink(d, Paint.SOLID, color);
            for (int row = -4; row <= 4; row++) {
                double offset = row * .11;
                double start = (1 + Math.sin(13.7 * row)) * (.06 + .19 * tear);
                double end = 1 - (1 + Math.sin(8.3 * row)) * (.06 + .18 * tear);
                Section last = null;
                for (int i = 0; i <= 128; i++) {
                    double t = i / 128.;
                    double u = start + (end - start) * t;
                    double profile = Math.sin(Math.PI * t);
                    double y =
                            bend * 4 * u * (1 - u)
                                    + width
                                            * offset
                                            * (thick + tear)
                                            * (1 + .22 * Math.sin(10 * u + row));
                    double ragged = 1 + .13 * Math.sin(89 * u + row) + .12 * Math.sin(153 * u);
                    double half = width * .092 * thick * profile * ragged;
                    double alpha = Math.min(1, 4 * profile) * (1 - tear * tear);
                    float x = (float) (length * (u - .5));
                    Section next =
                            new Section(
                                    plane.point(x, (float) (y + half), 0),
                                    plane.point(x, (float) (y - half), 0),
                                    alpha,
                                    alpha,
                                    (float) u);
                    if (last != null) ink.join(last, next);
                    last = next;
                }
            }
        }
    }

    private record Section(Vec3 outer, Vec3 inner, double a, double b, float u) {}

    private record Ink(FxDraw d, VertexConsumer out, boolean light, int color) {
        Ink(FxDraw d, Paint paint, int color) {
            this(
                    d,
                    paint == Paint.LIGHT
                            ? d.light(Paper.WHITE)
                            : d.cover(paint == Paint.GRAIN ? Paper.STREAKS : Paper.WHITE),
                    paint == Paint.LIGHT,
                    color);
        }

        void join(Section a, Section b) {
            pair(a, false);
            pair(b, true);
            if (light) {
                pair(b, false);
                pair(a, true);
            }
        }

        private void pair(Section s, boolean reverse) {
            if (reverse) vertex(s.inner, s.b, s.u, 1);
            vertex(s.outer, s.a, s.u, 0);
            if (!reverse) vertex(s.inner, s.b, s.u, 1);
        }

        private void vertex(Vec3 p, double alpha, float u, float v) {
            float amount = (float) alpha * d.alpha;
            if (light) d.light(out, p, color, amount, u, v);
            else d.cover(out, p, color, amount, u, v);
        }
    }

    private static final class Paper {
        static final ResourceLocation WHITE = texture(1);
        static final ResourceLocation STREAKS = texture(128);

        private static ResourceLocation texture(int size) {
            NativeImage image = new NativeImage(size, size, false);
            Random random = new Random(1004);
            for (int y = 0; y < size; y++) {
                double opacity = Math.pow(random.nextDouble(), 3);
                for (int x = 0; x < size; x++) {
                    double wave = .7 + .3 * Math.sin(.09 * x + 13 * y);
                    int alpha = size == 1 ? 255 : (int) (255 * opacity * wave);
                    image.setPixelRGBA(x, y, alpha << 24 | 0xffffff);
                }
            }
            return Minecraft.getInstance()
                    .getTextureManager()
                    .register("trial_ribbon", new DynamicTexture(image));
        }
    }
}
