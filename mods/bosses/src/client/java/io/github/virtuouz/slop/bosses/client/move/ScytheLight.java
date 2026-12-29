package io.github.virtuouz.slop.bosses.client.move;

import com.google.gson.annotations.SerializedName;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The light a turning blade leaves behind. There is no wheel here: each stroke starts at a point of
 * the weapon and lies where that point has been, so the eye closes the circle by itself.
 */
final class ScytheLight {
    private static final ResourceLocation STREAKS =
            SlopBosses.id("textures/effect/aveline_streaks.png");
    private static final ResourceLocation GLOW = SlopBosses.id("textures/effect/aveline_glow.png");
    private static final int TEAL = 0x8ffbe6;
    private static final int EMBER = 0xff7a2e;
    // The painted strokes repeat after so many turns.
    private static final float LOOP = 4;
    // Light older than this is gone, even if the blade stands still. In ticks.
    private static final float LIFE = 7;
    // No strand is longer than this, in turns.
    private static final float WHOLE = .78F;
    // The shaft is so far behind the middle of the weapon.
    private static final float SHAFT = 9;

    // Up and back from the middle of the weapon. Along the blade from its point to its heel, each
    // place farther out than the last: every ring of the ribbon has one place it comes from.
    private static final float[][] BLADE = {
        {10, -15.2F}, {15.2F, -13.2F}, {19.5F, -9.8F}, {22.6F, -5}, {24.2F, 0}, {23.9F, 6}
    };
    // The back of the blade, the farthest of its light, and the butt.
    private static final float[][] HORN = {{20, -16}, {27, -11.5F}, {31, -5.5F}, {32, 1}};
    private static final int STRANDS = 46;
    private static final float[][] BUTT = {{-32, 9}, {-36.5F, 9}};

    /** What else than the weapon leaves light: a thinner one, upwards from its point. */
    enum Edge {
        /** The point of a leg. */
        @SerializedName("foot")
        FOOT(24, 0, 3, 8, 15),
        @SerializedName("talon")
        TALON(11, 0, 1.5F, 3.5F, 6);

        private final int strands;
        private final float[][] line;

        Edge(int strands, float... up) {
            this.strands = strands;
            line = new float[up.length][];
            for (int i = 0; i < up.length; i++) {
                line[i] = new float[] {up[i], 0};
            }
        }

        /** Its light between two shares of its length. */
        private float[][] part(float from, float to) {
            float[][] cut = new float[4][];
            for (int i = 0; i < 4; i++) {
                Vector3f p = along(line, from + (to - from) * i / 3);
                cut[i] = new float[] {p.y, p.z};
            }
            return cut;
        }
    }

    /** Everything about one moment of the weapon. */
    record Moment(Matrix4f pose, float turned, float time) {}

    /**
     * How the weapon meets the floor at one moment.
     *
     * @param strength 0 for not at all
     * @param way where the sparks fly
     * @param burst whether they fly to all sides
     */
    record Bite(float strength, float x, float z, Vector3f way, boolean burst) {
        static final Bite NONE = new Bite(0, 0, 0, new Vector3f(0, 0, 1), false);
    }

    private final MultiBufferSource buffers;
    private final Moment[] past;
    private final float tail;
    private final float heat;
    private final float effects;
    private final float day;
    private final float life;
    private final float split;
    private final float whole;
    private final float fray;
    // Null for the weapon.
    @Nullable private final Edge edge;

    /**
     * @param past from this moment backwards, close enough together to look round
     * @param split how much of the light has run into where the blade struck, from 0 to 1
     * @param open no strand is longer than this, in turns, or 0 for less than one circle
     * @param fray how far the light flies apart, from 0 to 1
     * @param edge what it comes from, or null for the weapon
     * @param day 0 in the dark, 1 in full light, where added light soon goes white
     */
    ScytheLight(
            MultiBufferSource buffers,
            Moment[] past,
            float tail,
            float heat,
            float effects,
            float day,
            float since,
            float split,
            float open,
            float fray,
            @Nullable Edge edge) {
        this.buffers = buffers;
        this.past = past;
        this.tail = tail;
        this.heat = heat;
        this.effects = effects;
        this.day = day;
        this.split = split;
        whole = open > 0 ? open : WHOLE;
        this.fray = fray;
        this.edge = edge;
        life = since > 0 ? Math.min(since, LIFE) : LIFE;
    }

    /**
     * Older light falls in towards the way the weapon's middle went, so that a circle comes out as
     * a ribbon that runs after it.
     *
     * @param past from this moment backwards
     */
    static void unwind(List<Moment> past, float amount) {
        if (amount < .001F) return;
        for (int i = 1; i < past.size(); i++) {
            Moment m = past.get(i);
            float k = 1 - amount * smooth((past.getFirst().time - m.time) / 5);
            past.set(i, new Moment(new Matrix4f(m.pose).scale(1, k, k), m.turned, m.time));
        }
    }

    private static float hash(float n) {
        float s = (float) Math.sin(n * 127.1F + 11.7F) * 43758.547F;
        return s - (float) Math.floor(s);
    }

    private static float noise(float x, float seed) {
        float i = (float) Math.floor(x), f = x - i, k = f * f * (3 - 2 * f);
        float a = hash(i + seed * 61.7F);
        return a + (hash(i + 1 + seed * 61.7F) - a) * k;
    }

    private static int blend(int a, int b, float k) {
        int c = 0;
        for (int i = 0; i < 24; i += 8)
            c |= Math.round(((a >> i) & 255) + (((b >> i) & 255) - ((a >> i) & 255)) * k) << i;
        return c;
    }

    private static float smooth(float x) {
        x = Math.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static Vector3f along(float[][] line, float v) {
        float p = v * (line.length - 1);
        int i = Math.min((int) p, line.length - 2);
        float f = p - i;
        float[] a = line[i], b = line[i + 1];
        return new Vector3f(0, a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f);
    }

    private static void vertex(
            VertexConsumer out,
            Vector3f p,
            int color,
            float alpha,
            boolean light,
            float u,
            float v) {
        // Added light has no opacity of its own: it gets darker instead.
        // Close to the eye a stroke fills half the picture, so it gives less there.
        float k = light ? alpha * (.4F + .6F * smooth((p.length() - 1.5F) / 6)) : 1;
        out.addVertex(p.x, p.y, p.z)
                .setColor(
                        Math.clamp((int) (((color >> 16) & 255) * k), 0, 255),
                        Math.clamp((int) (((color >> 8) & 255) * k), 0, 255),
                        Math.clamp((int) ((color & 255) * k), 0, 255),
                        light ? 255 : Math.clamp((int) (255 * alpha), 0, 255))
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0, 1, 0);
    }

    private VertexConsumer solid() {
        return buffers.getBuffer(RenderType.entityTranslucentEmissive(STREAKS, false));
    }

    private VertexConsumer light(ResourceLocation texture) {
        return buffers.getBuffer(RenderType.eyes(texture));
    }

    /**
     * One stroke, made of lanes that each end where they like.
     *
     * @param line where the light comes from
     * @param row its painting begins here, 32 rows of 64
     */
    private record Stroke(
            float[][] line, int lanes, float aside, int row, float opacity, boolean light) {}

    private void sweep(Stroke s, Shape length) {
        if (split > 0) {
            comb(s, length);
            return;
        }
        VertexConsumer out = s.light ? light(STREAKS) : solid();
        Vector3f[] last = null;
        float[] lastAlpha = null;
        float before = 0;
        // By day the bright strokes keep their color instead of adding to the sky's.
        int tint = s.row == 0 || s.light ? 0xffffff : blend(0xf4fffc, 0xdcfaf4, day);
        for (Moment m : past) {
            float gone = past[0].turned - m.turned, age = past[0].time - m.time;
            // Two edges for each lane. They only part where the light frays.
            Vector3f[] row = new Vector3f[s.lanes * 2];
            float[] alpha = new float[s.lanes];
            Vector3f edge = null;
            for (int j = 0; j <= s.lanes; j++) {
                Vector3f p = along(s.line, (float) j / s.lanes);
                p.x = s.aside;
                // Air tears at the light: the farther behind, the less it keeps to the circle.
                float tear =
                        smooth(gone * 3) * (noise(m.turned * 6 + 1.2F * j / s.lanes, s.row) - .5F);
                p.y *= 1 + .1F * tear;
                p.z *= 1 + .1F * tear;
                if (j > 0) {
                    row[j * 2 - 2] = burst(edge, p, gone, j + s.row);
                    row[j * 2 - 1] = burst(p, edge, gone, j + s.row);
                }
                edge = p;
            }
            for (Vector3f p : row) m.pose.transformPosition(p);
            for (int j = 0; j < s.lanes; j++) {
                float v = (j + .5F) / s.lanes;
                // Bound to the place, not to the blade: the gaps stay behind as it races on.
                float torn =
                        .4F
                                + .5F * noise(m.turned * 5.3F, j + s.row)
                                + .45F * noise(m.turned * 1.7F + j * .22F, s.row + 9);
                // Frayed: some are gone at once, some last.
                torn *= 1 + fray * (1.5F * hash(j * 3.7F + s.row) - 1);
                // Never all the way round: some of the circle is always open.
                float reach = Math.min(tail * length.of(v) * torn, whole);
                float left = reach < .001F ? 0 : 1 - gone / reach;
                float old = fresh(age);
                alpha[j] = s.opacity * heat * smooth(left * 2.6F) * old;
            }
            float u = m.turned / LOOP;
            if (last != null && u != before) {
                for (int j = 0; j < s.lanes; j++) {
                    if (alpha[j] < .01F && lastAlpha[j] < .01F) continue;
                    // One row of the painting each: across a slanted quad it would tear into teeth.
                    float a = (s.row + (float) Math.floor(32 * (j + .5F) / s.lanes) + .5F) / 64,
                            b = a;
                    vertex(out, last[j * 2], tint, lastAlpha[j], s.light, before, a);
                    vertex(out, last[j * 2 + 1], tint, lastAlpha[j], s.light, before, b);
                    vertex(out, row[j * 2 + 1], tint, alpha[j], s.light, u, b);
                    vertex(out, row[j * 2], tint, alpha[j], s.light, u, a);
                    if (!s.light) continue;
                    vertex(out, row[j * 2], tint, alpha[j], true, u, a);
                    vertex(out, row[j * 2 + 1], tint, alpha[j], true, u, b);
                    vertex(out, last[j * 2 + 1], tint, lastAlpha[j], true, before, b);
                    vertex(out, last[j * 2], tint, lastAlpha[j], true, before, a);
                }
            }
            last = row;
            lastAlpha = alpha;
            before = u;
        }
    }

    /**
     * After a hard stop the strands fly apart: away from the shaft, and each up or down by an
     * amount of its own, so that they don't stack up to a barrel. They run out to a point.
     *
     * @param other the strand's other edge
     */
    private Vector3f burst(Vector3f at, Vector3f other, float gone, float lane) {
        Vector3f p = new Vector3f(at);
        if (fray < .01F) return p;
        float k = fray * smooth(gone * 3);
        p.lerp(other, .5F * Math.min(1, k * (.4F + 1.2F * smooth(gone * 2.2F))));
        p.z = SHAFT + (p.z - SHAFT) * (1 + k * (.1F + .45F * hash(lane + 5)));
        p.y += k * 26 * (hash(lane * 1.7F + 23) - .35F);
        return p;
    }

    /**
     * The same light as single strands, for a cut that comes straight at the eye, where even lanes
     * would hang there like a curtain. Each has a width, a length and a place of its own, fades
     * from the point of the blade to its heel and ends in a tip.
     */
    private void comb(Stroke s, Shape length) {
        VertexConsumer out = s.light ? light(STREAKS) : solid();
        int tint = s.row == 0 || s.light ? 0xffffff : blend(0xf4fffc, 0xdcfaf4, day);
        boolean blade = s.row == 0;
        int strands = !blade ? s.lanes : edge == null ? STRANDS : edge.strands;
        for (int j = 0; j < strands; j++) {
            float id = j + s.row * 3.1F;
            // Close together at the point, far apart at the heel.
            float v = (j + .8F * hash(id + 401)) / strands;
            if (blade) v = (float) Math.pow(v, 1.35F);
            float fat = hash(id + 402);
            // Most are hairs, a few are broad.
            float wide =
                    (.0025F + .06F * fat * fat * fat)
                            * (blade ? 1.15F - .6F * v : 1.6F)
                            * (edge == null ? 1 : 1.7F);
            float reach =
                    Math.min(tail * length.of(v) * (.18F + 1.15F * hash(id + 403)), whole)
                            * (blade ? 1.1F - .45F * v : 1);
            float shine = s.opacity * heat * (blade ? 1.1F - .8F * v : 1);
            float drift = (hash(id + 404) - .5F) * .1F;
            float a = (s.row + (float) Math.floor(32 * Math.min(.99F, v)) + .5F) / 64;
            Vector3f c = null, d = null;
            float before = 0, last = 0;
            for (Moment m : past) {
                float gone = past[0].turned - m.turned;
                float left = reach < .001F ? 0 : 1 - gone / reach;
                float alpha = shine * smooth(left * 1.8F) * fresh(past[0].time - m.time);
                // The blow gathers the light: at the blade it all runs into where it struck.
                float near = split * (1 - smooth(gone / Math.max(.02F, reach)));
                float at = v + drift * smooth(gone * 5);
                if (blade) at += (STRUCK - at) * near;
                float w = wide * (float) Math.sqrt(Math.max(0, left)) * (1 - .75F * near);
                Vector3f p = along(s.line, Math.clamp(at - w, 0, 1));
                Vector3f q = along(s.line, Math.clamp(at + w, 0, 1));
                p.x = q.x = s.aside;
                m.pose.transformPosition(p);
                m.pose.transformPosition(q);
                float u = m.turned / LOOP;
                if (c != null && u != before && alpha + last > .01F) {
                    vertex(out, c, tint, last, s.light, before, a);
                    vertex(out, d, tint, last, s.light, before, a);
                    vertex(out, q, tint, alpha, s.light, u, a);
                    vertex(out, p, tint, alpha, s.light, u, a);
                    if (s.light) {
                        vertex(out, p, tint, alpha, true, u, a);
                        vertex(out, q, tint, alpha, true, u, a);
                        vertex(out, d, tint, last, true, before, a);
                        vertex(out, c, tint, last, true, before, a);
                    }
                }
                c = p;
                d = q;
                before = u;
                last = alpha;
                if (left <= 0) break;
            }
        }
    }

    // Where along the blade the horn meets the floor.
    private static final float STRUCK = .68F;

    /** 1 for light just left, 0 for the oldest there may be. */
    private float fresh(float age) {
        float fade = Math.min(3, life * .4F);
        return 1 - smooth((age - life + fade) / fade);
    }

    private interface Shape {
        float of(float v);
    }

    /** A soft band of light around the way of one point, as wide as told. */
    private void bloom(float y, float z, float wide, int color, float strength, float part) {
        VertexConsumer out = light(GLOW);
        float far = (float) Math.hypot(y, z);
        Vector3f a = null, b = null;
        float last = 0;
        for (Moment m : past) {
            float gone = past[0].turned - m.turned, age = past[0].time - m.time;
            float left = tail < .001F ? 0 : 1 - gone / (tail * part);
            float alpha =
                    strength * heat * effects * smooth(left) * smooth(gone / .05F) * fresh(age);
            Vector3f c = m.pose.transformPosition(new Vector3f(0, y, z).mul(1 - wide / far));
            Vector3f d = m.pose.transformPosition(new Vector3f(0, y, z).mul(1 + wide / far));
            if (a != null && (alpha > .005F || last > .005F))
                both(out, color, a, b, d, c, last, alpha, .75F, 0, 1);
            a = c;
            b = d;
            last = alpha;
        }
    }

    private static void both(
            VertexConsumer out,
            int color,
            Vector3f a,
            Vector3f b,
            Vector3f c,
            Vector3f d,
            float first,
            float second,
            float u,
            float v,
            float w) {
        vertex(out, a, color, first, true, u, v);
        vertex(out, b, color, first, true, u, w);
        vertex(out, c, color, second, true, u, w);
        vertex(out, d, color, second, true, u, v);
        vertex(out, d, color, second, true, u, v);
        vertex(out, c, color, second, true, u, w);
        vertex(out, b, color, first, true, u, w);
        vertex(out, a, color, first, true, u, v);
    }

    void draw() {
        if (heat < .01F || past.length < 2) return;
        if (edge != null) {
            limb(edge);
            return;
        }
        // As wide as the blade is long. The outside lasts longest and leaves the middle open.
        sweep(new Stroke(BLADE, 32, -1.2F, 0, .95F, false), v -> .5F + .75F * v);
        sweep(new Stroke(BUTT, 11, 0, 32, .5F, false), v -> .22F);
        // From the horn, thin and hot, on a plane of its own.
        Shape tip = v -> .55F + .45F * (float) Math.sin(v * 3.1F);
        sweep(new Stroke(HORN, 16, 1.6F, 32, .96F, false), tip);
        if (effects <= 0) return;
        sweep(new Stroke(HORN, 16, 1.6F, 32, .24F - .14F * day, true), v -> .4F * tip.of(v));
        sweep(new Stroke(BLADE, 32, -1.2F, 0, .8F, true), v -> .2F + .4F * v);
        gleam(BLADE, 3.4F, TEAL, .4F);
        gleam(BLADE, .5F, 0xe8fff6, .9F);
        edge(1);
        edge(-1);
        rim(HORN[2], .7F, 0xe8fff6, 1);
        rim(HORN[2], 4.5F, TEAL, .34F);
        rim(BLADE[BLADE.length - 1], 3, EMBER, .3F);
        rim(BLADE[BLADE.length - 1], .35F, TEAL, .7F);
        bloom(28, -12, 11, TEAL, .28F - .12F * day, .8F);
        bloom(17, -12, 13, TEAL, .3F, .16F);
    }

    private void limb(Edge of) {
        // In the sun thin strands drown, so there the upper part gets a bright bed. The two share
        // the
        // width: one on top of the other, they would flicker through each other.
        float part = day > 0 ? .45F : 1;
        sweep(new Stroke(of.part(0, part), 0, 0, 0, .95F, false), v -> 1);
        if (part < 1) {
            Shape bed = v -> .9F - .45F * v;
            sweep(new Stroke(of.part(part, 1), 9, 0, 32, .72F * day, false), bed);
        }
        if (effects <= 0) return;
        float sun = 1 + .8F * day;
        sweep(new Stroke(of.line, 0, 0, 0, .7F * sun, true), v -> .5F);
        if (of == Edge.TALON) {
            gleam(of.line, 1.7F, EMBER, .55F * sun);
            gleam(of.line, .4F, 0xfff0dc, .8F);
        }
        rim(of.line[0], .55F * sun, 0xe8fff6, 1);
        rim(of.line[0], 3.2F, TEAL, .32F * sun);
    }

    /** A thread that always faces the eye: seen edge on, the ribbons have no width. */
    private void rim(float[] at, float wide, int color, float strength) {
        VertexConsumer out = light(GLOW);
        Vector3f spot = null, a = null, b = null;
        float before = 0;
        for (Moment m : past) {
            Vector3f p = new Vector3f(0, at[0], at[1]);
            p = burst(p, p, past[0].turned - m.turned, at[0]);
            m.pose.transformPosition(p);
            if (spot != null) {
                Vector3f way = new Vector3f(p).sub(spot);
                if (way.lengthSquared() < 1e-6F) continue;
                float left = 1 - (past[0].turned - m.turned) / Math.max(.001F, tail * .8F);
                float old = fresh(past[0].time - m.time);
                float whole = smooth(noise(m.turned * 6.1F, at[0]) * 2.2F - .35F);
                float alpha = strength * heat * smooth(left * 1.5F) * old * whole;
                Vector3f side = way.cross(p).normalize().mul(wide / 16);
                Vector3f c = new Vector3f(p).sub(side), d = new Vector3f(p).add(side);
                if (a != null && alpha + before > .01F)
                    both(out, color, a, b, d, c, before, alpha, .75F, 0, 1);
                a = c;
                b = d;
                before = alpha;
            }
            spot = p;
        }
    }

    /** A shine along the blade, also while it is held still: the sign before the throw. */
    private void gleam(float[][] line, float wide, int color, float strength) {
        VertexConsumer out = light(GLOW);
        Vector3f spot = null, a = null, b = null;
        float before = 0;
        for (int i = 0; i <= 20; i++) {
            float v = i / 20F;
            Vector3f p = past[0].pose.transformPosition(along(line, v).mul(.92F));
            // In front of the blade, whichever side one sees.
            p.sub(new Vector3f(p).normalize().mul(.14F));
            if (spot != null) {
                Vector3f side = new Vector3f(p).sub(spot).cross(p).normalize().mul(wide / 16);
                Vector3f c = new Vector3f(p).sub(side), d = new Vector3f(p).add(side);
                float alpha = strength * heat * smooth(v * 5) * smooth((1 - v) * 5);
                if (a != null) both(out, color, a, b, d, c, before, alpha, .75F, 0, 1);
                a = c;
                b = d;
                before = alpha;
            }
            spot = p;
        }
    }

    /** The cutting edge itself: white where it is now, drawn out along its turn. */
    private void edge(float aside) {
        VertexConsumer out = light(GLOW);
        int lanes = 14;
        // Single strands leave no closed sheet of light on the blade.
        float far = split > 0 ? .022F : .085F;
        Vector3f[] last = null;
        float before = 0;
        for (Moment m : past) {
            float gone = past[0].turned - m.turned;
            float old = (past[0].time - m.time) / 1.6F;
            float alpha = heat * (1 - smooth(gone / far)) * (1 - smooth(old));
            Vector3f[] row = new Vector3f[lanes + 1];
            for (int j = 0; j <= lanes; j++) {
                Vector3f p = along(BLADE, (float) j / lanes);
                p.x = aside;
                row[j] = m.pose.transformPosition(p);
            }
            if (last != null)
                for (int j = 0; j < lanes; j++) {
                    float k = .55F + .45F * hash(j + 3);
                    both(
                            out,
                            0xd8fff4,
                            last[j],
                            last[j + 1],
                            row[j + 1],
                            row[j],
                            before * k,
                            alpha * k,
                            .75F,
                            .5F,
                            .5F);
                }
            last = row;
            before = alpha;
            if (gone > far || old > 1) break;
        }
    }

    /** Light on the floor under the weapon. The stage's own floor is at 0. */
    void floor(Matrix4f stage, float x, float z, Vector3f way, float strength) {
        if (strength < .01F) return;
        VertexConsumer out = light(GLOW);
        Vector3f side = new Vector3f(-way.z, 0, way.x);
        Vector3f[] c = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            float l = i < 2 ? -52 : 52, w = i == 0 || i == 3 ? -30 : 30;
            c[i] =
                    stage.transformPosition(
                            new Vector3f(
                                    x + way.x * l + side.x * w, .25F, z + way.z * l + side.z * w));
        }
        float[] u = {0, 0, .5F, .5F}, v = {0, 1, 1, 0};
        for (int i = 0; i < 8; i++) {
            int j = i < 4 ? i : 7 - i;
            vertex(out, c[j], 0x4fd6c6, strength * effects, true, u[j], v[j]);
        }
    }

    /**
     * Sparks and chips from where the weapon bites. They fly the way its lower side runs.
     *
     * @param samples twelve a tick
     */
    void grit(Matrix4f stage, IntFunction<Bite> samples, float now) {
        int latest = (int) (now * 12);
        scar(light(GLOW), stage, samples, latest);
        // One kind after the other: only one buffer is open at a time.
        flying(stage, samples, now, latest, false);
        flying(stage, samples, now, latest, true);
    }

    private void flying(
            Matrix4f stage, IntFunction<Bite> samples, float now, int latest, boolean chips) {
        VertexConsumer out = chips ? solid() : light(GLOW);
        for (int i = Math.max(0, latest - 100); i <= latest; i++) {
            Bite s = samples.apply(i);
            if (s.strength() <= .05F) continue;
            Vector3f way = s.way();
            for (int k = 0; k < (s.burst() ? 9 : 3); k++) {
                float id = i * (s.burst() ? 9 : 3) + k, age = now - i / 12F;
                boolean chip = hash(id + 5) < .22F;
                if (chip != chips) continue;
                float life = chip ? 8 : 2 + 3.5F * hash(id + 1);
                if (s.burst()) {
                    float a = hash(id + 11) * 6.283F;
                    way = new Vector3f((float) Math.sin(a), 0, (float) Math.cos(a));
                }
                if (age >= life || hash(id + 9) > s.strength() * .8F) continue;
                float speed = (chip ? 5 : 13) * (.45F + hash(id + 2));
                float fan = (hash(id + 3) - .5F) * (chip ? 1.3F : .55F);
                Vector3f go =
                        new Vector3f(
                                way.x * speed - way.z * speed * fan,
                                (chip ? 5 : 3) + 7 * hash(id + 4) * hash(id + 6),
                                way.z * speed + way.x * speed * fan);
                float fall = chip ? .9F : .75F, slow = 1 - age * .05F;
                Vector3f p =
                        new Vector3f(
                                s.x() + go.x * age * slow,
                                .5F + go.y * age - fall * age * age,
                                s.z() + go.z * age * slow);
                if (p.y < .3F) continue;
                Vector3f v = new Vector3f(go.x, go.y - 2 * fall * age, go.z);
                float fade = 1 - age / life;
                if (chip) {
                    speck(out, stage, p, id, .8F + .8F * hash(id + 7), age);
                } else {
                    Vector3f a = stage.transformPosition(new Vector3f(p));
                    Vector3f b =
                            stage.transformPosition(new Vector3f(p).sub(v.mul(.16F + .4F * fade)));
                    Vector3f w =
                            new Vector3f(b).sub(a).cross(new Vector3f(a)).normalize().mul(.028F);
                    both(
                            out,
                            hash(id + 8) < .3F ? TEAL : EMBER,
                            new Vector3f(a).sub(w),
                            new Vector3f(a).add(w),
                            new Vector3f(b).add(w),
                            new Vector3f(b).sub(w),
                            2 * fade * effects,
                            .5F * fade * effects,
                            .75F,
                            .3F,
                            .7F);
                }
            }
        }
    }

    /**
     * The floor breaks open where the weapon struck, and its light runs out along the cracks.
     *
     * @param since ticks since then
     * @param force 1 for the longest cracks
     */
    void cracks(Matrix4f stage, float x, float z, float since, float force) {
        if (since <= 0 || since > CRACKED) return;
        float front = 62 * force * (1 - (float) Math.exp(-since * .62F));
        for (int pass = 0; pass < 3; pass++) {
            VertexConsumer out = pass == 0 ? solid() : light(GLOW);
            for (int i = 0; i < 11; i++) {
                float a = (i + .75F * hash(i + 71)) / 11 * 6.283F;
                crack(out, stage, new Vector3f(x, 0, z), a, 0, i, since, front, pass);
            }
        }
    }

    private void crack(
            VertexConsumer out,
            Matrix4f stage,
            Vector3f from,
            float angle,
            float start,
            int id,
            float since,
            float front,
            int pass) {
        boolean fork = id >= 100;
        float end = start + (fork ? 16 : 26 + 32 * hash(id + 83)), dist = start;
        Vector3f p = from;
        for (int k = 0; dist < Math.min(end, front); k++) {
            float seed = id * 17 + k, a = angle + 1.5F * (hash(seed + 301) - .5F);
            float l = Math.min(4 + 5 * hash(seed + 302), front - dist);
            Vector3f way = new Vector3f((float) Math.sin(a), 0, (float) Math.cos(a));
            Vector3f q = new Vector3f(p).add(way.x * l, 0, way.z * l);
            float wide = (fork ? .55F : 1) * (1.05F - .8F * (dist - start) / (end - start));
            float cool = 1 - since / CRACKED;
            if (pass == 0) {
                Vector3f[] c = flat(stage, p, q, way, wide, .2F);
                for (int side = 0; side < 4; side++)
                    vertex(out, c[side], 0x2a2630, .9F * smooth(cool * 3), false, SOLID_U, SOLID_V);
            } else {
                // White where it runs, then teal, last the embers near the middle.
                float run = (float) Math.exp(-(front - dist) / 9) * smooth((6 - since) / 4);
                float glow = run + .75F * smooth(cool * 1.6F - .012F * dist);
                int color = blend(blend(EMBER, TEAL, smooth(cool * 2 - .7F)), 0xf0fff8, run * .8F);
                Vector3f[] c =
                        flat(stage, p, q, way, pass == 1 ? wide * .9F : wide * 5 + 1.5F, .35F);
                float s = glow * effects * (pass == 1 ? 1 : .3F);
                both(out, color, c[0], c[1], c[2], c[3], s, s, .75F, .1F, .9F);
            }
            if (!fork && k == 2 && hash(id + 91) < .75F)
                crack(
                        out,
                        stage,
                        q,
                        angle + (hash(id + 92) < .5F ? -.9F : .9F),
                        dist + l,
                        id + 100,
                        since,
                        front,
                        pass);
            dist += l;
            p = q;
        }
    }

    private static final float CRACKED = 14;

    /** A strip on the floor from p to q. */
    private static Vector3f[] flat(
            Matrix4f stage, Vector3f p, Vector3f q, Vector3f way, float wide, float y) {
        Vector3f[] c = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            Vector3f at = i < 2 ? p : q;
            float w = i == 0 || i == 3 ? -wide : wide;
            c[i] = stage.transformPosition(new Vector3f(at.x - way.z * w, y, at.z + way.x * w));
        }
        return c;
    }

    /** The groove glows on for a while after the blade has left it. */
    private void scar(VertexConsumer hot, Matrix4f stage, IntFunction<Bite> samples, int now) {
        for (int i = Math.max(0, now / 6 * 6 - 168); i <= now; i += 6) {
            Bite s = samples.apply(i);
            float left = s.strength() * (1 - (now - i) / 168F);
            if (left < .02F) continue;
            Vector3f way = s.way();
            float x = s.x(), z = s.z(), l = 9 + 6 * hash(i), w = .9F;
            Vector3f[] c = new Vector3f[4];
            for (int j = 0; j < 4; j++) {
                float a = j < 2 ? -l : l, b = j == 0 || j == 3 ? -w : w;
                c[j] =
                        stage.transformPosition(
                                new Vector3f(
                                        x + way.x * a - way.z * b, .3F, z + way.z * a + way.x * b));
            }
            both(hot, EMBER, c[0], c[1], c[2], c[3], left * .3F, left * .3F, .75F, 0, 1);
        }
    }

    private void speck(
            VertexConsumer out, Matrix4f stage, Vector3f p, float id, float size, float age) {
        Matrix4f m =
                new Matrix4f(stage)
                        .translate(p)
                        .rotateXYZ(age * (1 + hash(id)), id, age * (1 + hash(id + 1)));
        float[][] c = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (int side = 0; side < 2; side++)
            for (float[] q : c) {
                Vector3f v =
                        side == 0
                                ? new Vector3f(q[0] * size * .5F, q[1] * size * .5F, 0)
                                : new Vector3f(0, q[0] * size * .5F, q[1] * size * .5F);
                // The painting's darkest place.
                vertex(
                        out,
                        m.transformPosition(v),
                        side == 0 ? 0x5a5560 : 0x3a3640,
                        1,
                        false,
                        SOLID_U,
                        SOLID_V);
            }
    }

    /**
     * The floor torn open along a line. It opens where the blade gets to and stays open: a dark
     * jagged gap, slabs of floor pushed up on both sides, light in it that cools.
     *
     * @param line x, z, when it opens there, and half its width
     * @param floor the picture of what the floor is made of
     * @param left 1 while it is open, 0 once it has closed again
     * @param light of the place, for the stone
     */
    static void furrow(
            MultiBufferSource buffers,
            ResourceLocation floor,
            Matrix4f stage,
            float[][] line,
            float now,
            float effects,
            float left,
            int light) {
        for (int pass = -1; pass < 3; pass++) {
            VertexConsumer out =
                    pass > 0
                            ? buffers.getBuffer(RenderType.eyes(GLOW))
                            : buffers.getBuffer(
                                    RenderType.entityCutoutNoCull(pass < 0 ? floor : GLOW));
            for (int i = 0; i < line.length - 1; i++) {
                float[] a = line[i], b = line[i + 1];
                float age = now - a[2];
                if (age <= 0) break;
                Vector3f way = new Vector3f(b[0] - a[0], 0, b[1] - a[1]);
                float done = Math.clamp(age / Math.max(.02F, b[2] - a[2]), 0, 1);
                Vector3f p = new Vector3f(a[0], 0, a[1]);
                Vector3f q = new Vector3f(p).add(new Vector3f(way).mul(done));
                way.normalize();
                // Each place gapes a little later than it tears.
                float wa = left * a[3] * gape(age) * (.7F + .6F * hash(i * 3 + 1));
                float wb = left * b[3] * gape(now - b[2]) * (.7F + .6F * hash(i * 3 + 4));
                float ja = (hash(i * 5 + 2) - .5F) * a[3], jb = (hash(i * 5 + 7) - .5F) * b[3];
                Vector3f[] c = {
                    beside(stage, p, way, ja - wa),
                    beside(stage, p, way, ja + wa),
                    beside(stage, q, way, jb + wb),
                    beside(stage, q, way, jb - wb)
                };
                if (pass == 0) {
                    Vector3f up = new Vector3f(0, 1, 0);
                    for (Vector3f v : c) stone(out, v, 0x17131c, light, up, .75F, .5F);
                    continue;
                }
                if (pass < 0) {
                    for (int side = -1; side <= 1; side += 2)
                        slab(
                                out,
                                stage,
                                p,
                                way,
                                side,
                                ja + side * (wa + .6F),
                                left * a[3],
                                i,
                                age,
                                light);
                    continue;
                }
                float hot = (float) Math.exp(-age * .16F) * smooth(age * 2) * effects;
                if (hot < .02F) continue;
                int color = blend(EMBER, blend(TEAL, 0xf0fff8, .5F), smooth(1.4F - age * .22F));
                float wide = pass == 1 ? .55F : 3.2F, s = hot * (pass == 1 ? 1 : .3F);
                both(
                        out,
                        color,
                        beside(stage, p, way, ja - wa * wide),
                        beside(stage, p, way, ja + wa * wide),
                        beside(stage, q, way, jb + wb * wide),
                        beside(stage, q, way, jb - wb * wide),
                        s,
                        s,
                        .75F,
                        .05F,
                        .95F);
            }
        }
    }

    private static float gape(float age) {
        return smooth(age / 1.6F);
    }

    private static Vector3f beside(Matrix4f stage, Vector3f p, Vector3f way, float far) {
        return stage.transformPosition(new Vector3f(p.x - way.z * far, .22F, p.z + way.x * far));
    }

    private static void slab(
            VertexConsumer out,
            Matrix4f stage,
            Vector3f p,
            Vector3f way,
            int side,
            float far,
            float wide,
            int i,
            float age,
            int light) {
        float id = i * 2.7F + side * 41;
        if (hash(id) < .38F) return;
        // Jolted up, then it settles.
        float up = smooth(age / .9F) * (1 + .7F * (float) Math.exp(-age * .8F) * smooth(age));
        float size = wide * (.5F + .8F * hash(id + 1));
        Matrix4f m =
                new Matrix4f(stage)
                        .translate(
                                p.x - way.z * (far + side * size * .5F),
                                size * (.55F * up - .5F),
                                p.z + way.x * (far + side * size * .5F))
                        .rotateY((float) Math.atan2(way.x, way.z) + hash(id + 2) - .5F)
                        .rotateZ(-side * up * (.35F + .5F * hash(id + 3)))
                        .scale(size * .55F, size * .32F, size * (.6F + .7F * hash(id + 4)));
        block(out, m, hash(id + 5) < .5F ? 0xe6e6ea : 0xb4b4bc, light, id);
    }

    /**
     * A loose stone: it flies, bounces no more than once, and lies there.
     *
     * @param floor the picture of what the floor is made of
     * @param left 1 while it lies there, 0 once it is gone
     * @param s x, z, when, speed right, up and back, size
     */
    static void stone(
            MultiBufferSource buffers,
            ResourceLocation floor,
            Matrix4f stage,
            float[] s,
            float id,
            float now,
            float left,
            int light) {
        float age = now - s[2];
        if (age <= 0) return;
        float fall = .8F, land = s[4] / fall, hop = s[4] * .28F, second = hop / fall;
        float t = Math.min(age, land), u = Math.clamp(age - land, 0, second);
        float far = t + u * .45F, lift = s[4] * t - fall * t * t;
        if (age > land) lift = hop * u - fall * u * u;
        float grow = left * smooth(age / .5F), turn = far * (.5F + hash(id));
        Matrix4f m =
                new Matrix4f(stage)
                        .translate(
                                s[0] + s[3] * far, lift + s[6] * (.45F * grow), s[1] + s[5] * far)
                        .rotateXYZ(turn, id * 1.3F + turn * .6F, turn * .4F)
                        .scale(s[6] * .5F * grow, s[6] * .42F * grow, s[6] * .6F * grow);
        block(
                buffers.getBuffer(RenderType.entityCutoutNoCull(floor)),
                m,
                hash(id + 3) < .5F ? 0xe6e6ea : 0xa6a6ae,
                light,
                id);
    }

    private static final int[][] SIDES = {
        {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}
    };

    private static void block(VertexConsumer out, Matrix4f m, int color, int light, float id) {
        // Each stone shows a piece of the floor of its own.
        float u = Math.round(hash(id + 8) * 10) / 16F, v = Math.round(hash(id + 9) * 10) / 16F;
        for (int[] n : SIDES) {
            Vector3f a = new Vector3f(n[0], n[1], n[2]), b = new Vector3f(n[1], n[2], n[0]);
            Vector3f c = new Vector3f(a).cross(b);
            Vector3f normal = m.transformDirection(new Vector3f(a)).normalize();
            for (int k = 0; k < 4; k++) {
                float x = k == 0 || k == 3 ? -1 : 1, y = k < 2 ? -1 : 1;
                Vector3f p = new Vector3f(a).add(b.x * x, b.y * x, b.z * x);
                p.add(c.x * y, c.y * y, c.z * y);
                stone(
                        out,
                        m.transformPosition(p),
                        color,
                        light,
                        normal,
                        u + (x + 1) * .16F,
                        v + (y + 1) * .16F);
            }
        }
    }

    private static void stone(
            VertexConsumer out, Vector3f p, int color, int light, Vector3f n, float u, float v) {
        out.addVertex(p.x, p.y, p.z)
                .setColor((color >> 16) & 255, (color >> 8) & 255, color & 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(n.x, n.y, n.z);
    }

    private static final float SOLID_U = 255.5F / 512, SOLID_V = 62.5F / 64;

    /** Between the claw and the weapon, only while she tugs. */
    void strands(Matrix4f stage, Vector3f claw, float time, float pull) {
        if (pull < .02F) return;
        VertexConsumer out = light(GLOW);
        Vector3f start = stage.transformPosition(new Vector3f(claw));
        // The shaft, not the middle of the turn.
        Vector3f end = past[0].pose.transformPosition(new Vector3f(0, 0, 9));
        for (int i = 0; i < 4; i++) {
            Vector3f a = null, b = null;
            for (int j = 0; j <= 24; j++) {
                float t = j / 24F, loose = t * (1 - t) * (1.9F - 1.3F * pull);
                Vector3f p = new Vector3f(start).lerp(end, t);
                p.x += loose * (float) Math.sin(time * 19 + i * 2.1F + t * 8);
                p.y += loose * (float) Math.sin(time * 15 + i * 1.7F + t * 10);
                Vector3f q = new Vector3f(p).add(0, .035F, 0);
                if (a != null)
                    both(out, i % 2 == 0 ? EMBER : TEAL, a, b, q, p, pull, pull, .75F, .2F, .8F);
                a = p;
                b = q;
            }
        }
    }
}
