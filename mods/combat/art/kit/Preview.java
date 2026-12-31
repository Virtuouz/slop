package io.github.virtuouz.slop.combat.impl.clip;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.move.Timing;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Inertia;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.OwnArm;
import io.github.virtuouz.slop.combat.impl.pose.OwnHold;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** A flat-floor rehearsal from the packed joints and the server path. */
public final class Preview {
    private static final boolean REVIEW = System.getenv("SKETCH_REVIEW") != null;
    private static final int W = Integer.getInteger("sketch.width", REVIEW ? 426 : 360);
    private static final int H = Integer.getInteger("sketch.height", REVIEW ? 360 : 272);
    private static final boolean CONTACTS = System.getenv("SKETCH_CONTACTS") != null;
    private static final int INK = 0x101723;
    private static final int MAIN = 0xd66848;
    // SLOP_FREE_ARM=ff5cc8 picks out the arm without a weapon, for a review of that arm.
    private static final int FREE =
            System.getenv("SLOP_FREE_ARM") == null
                    ? 0x5996aa
                    : Integer.parseInt(System.getenv("SLOP_FREE_ARM"), 16);
    private static final int STEEL = StudySword.PAINT[2];
    private static final int LIVE = 0xffcd64;

    private final Path dir;
    private final boolean mirror;
    private final Clip clip;
    private final Plan plan;
    private final Support support;
    private final Timing clock;
    private static final double SPEED =
            Double.parseDouble(System.getenv().getOrDefault("SKETCH_SPEED", "1.6"));

    private final float length;
    private final String node;
    // picture.txt beside the drawing: a shield's handle and facing per quarter tick, and
    // whether the clip is quiet (a guard pose, nothing in it is dangerous).
    private double[][] shield = new double[0][];
    private boolean quiet;

    static <T> T read(Path dir, String file, Codec<T> codec) throws IOException {
        var path = dir.resolve("data/sketch/slop_combat/" + file + ".json");
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(path)))
                .getOrThrow();
    }

    private Preview(
            Path dir,
            boolean mirror,
            float length,
            Plan plan,
            String node,
            Clip clip,
            Support support) {
        this.dir = dir;
        this.mirror = mirror;
        this.length = length;
        this.plan = plan;
        this.node = node;
        this.clip = clip;
        this.support = support;
        var base = Timing.of(plan.node(node), plan.graph().clock(), SPEED, 0);
        clock =
                plan.node(node)
                        .stride()
                        .ballistic()
                        .map(arc -> arc.clock(base, arc.descent(0)))
                        .orElse(base);
        quiet = plan.node(node).blows().isEmpty();
        var picture = dir.resolve("picture.txt");
        if (Files.exists(picture)) {
            try {
                var lines = Files.readAllLines(picture);
                quiet |= lines.contains("quiet");
                shield =
                        lines.stream()
                                .filter(s -> s.startsWith("shield "))
                                .map(s ->
                                        Arrays.stream(s.substring(7).split(" "))
                                                .mapToDouble(Double::parseDouble)
                                                .toArray())
                                .toArray(double[][]::new);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
        pair = shield.length == 0 && plan.track(node, "off") != null;
    }

    /** The shield's handle and the way its plate faces at a tick, in model axes. */
    private Vector3f[] carried(double t) {
        if (shield.length == 0) return null;
        int i = 0;
        while (i < shield.length - 2 && shield[i + 1][0] <= t) i++;
        double[] a = shield[i], b = shield[Math.min(shield.length - 1, i + 1)];
        float u = b[0] > a[0] ? (float) Math.clamp((t - a[0]) / (b[0] - a[0]), 0, 1) : 0;
        var out = new Vector3f[2];
        for (int k = 0; k < 2; k++) {
            out[k] =
                    new Vector3f((float) a[1 + 3 * k], (float) a[2 + 3 * k], (float) a[3 + 3 * k])
                            .lerp(
                                    new Vector3f(
                                            (float) b[1 + 3 * k],
                                            (float) b[2 + 3 * k],
                                            (float) b[3 + 3 * k]),
                                    u)
                            .normalize();
            if (mirror) out[k].x = -out[k].x;
        }
        return out;
    }

    // With a weapon in each hand, each is gold only through its own blows.
    private final boolean pair;

    private boolean live(String track, double t) {
        for (var blow : plan.node(node).blows())
            if (blow.track().equals(track) && t >= blow.at().first() && t < blow.at().end())
                return true;
        return false;
    }

    private static Preview validate(
            Path dir, boolean mirror, float length, Map<String, Preview> cells) throws IOException {
        var root = ResourceLocation.parse("sketch:cut");
        var paths = new HashMap<ResourceLocation, BladePath>();
        var indexes = new HashMap<ResourceLocation, Plan.SupportIndex>();
        var supports = new HashMap<ResourceLocation, Support>();
        var clips = new HashMap<ResourceLocation, Clip>();
        var plans = new java.util.LinkedHashMap<ResourceLocation, Plan>();
        // The light graph, and the heavy one beside it if the table has a heavy row.
        for (String file : new String[] {"cut", "heavy"}) {
            if (!Files.exists(dir.resolve("data/sketch/slop_combat/graph/" + file + ".json")))
                continue;
            var id = ResourceLocation.parse("sketch:" + file);
            var graph = read(dir, "graph/" + file, Graph.CODEC);
            var profile = read(dir, "profile/" + file, Profile.CODEC);
            for (var part : graph.nodes().values()) {
                var key = part.clip();
                if (clips.containsKey(key)) continue;
                String name = key.getPath();
                var path = read(dir, "path/" + name, BladePath.CODEC);
                var support = read(dir, "support/" + name, Support.CODEC);
                var clip =
                        Clip.read(
                                Files.readAllBytes(
                                        dir.resolve(
                                                "assets/sketch/slop_combat/clip/"
                                                        + name
                                                        + ".clip")));
                SupportBake.validate(support, clip, path);
                paths.put(key, path);
                clips.put(key, clip);
                supports.put(key, support);
                indexes.put(key, read(dir, "support/" + name, Plan.SupportIndex.CODEC));
            }
            plans.put(
                    id,
                    new Plan(
                            id,
                            graph,
                            Plan.of(id, graph, paths::get).getOrThrow().paths(),
                            profile));
        }
        Plan.bind(
                        root,
                        read(dir, "manifest/cut", Plan.Manifest.CODEC),
                        k ->
                                plans.containsKey(k)
                                        ? DataResult.success(plans.get(k))
                                        : DataResult.error(() -> "missing graph " + k),
                        k -> DataResult.success(indexes.get(k)))
                .getOrThrow();
        Preview first = null;
        var clearance = new StringBuilder();
        var floor = new StringBuilder("node\ttick\tclearance_px_outside_danger\n");
        var overlaps = new StringBuilder();
        for (var plan : plans.values()) {
            for (var entry : plan.graph().nodes().entrySet()) {
                var key = entry.getValue().clip();
                var preview =
                        new Preview(
                                dir,
                                mirror,
                                length,
                                plan,
                                entry.getKey(),
                                clips.get(key),
                                supports.get(key));
                cells.put(entry.getKey(), preview);
                preview.check(overlaps);
                floor.append(preview.contacts);
                if (preview.clear != null)
                    clearance.append(entry.getKey()).append(preview.clear).append('\n');
                if (first == null) first = preview;
            }
        }
        if (!clearance.isEmpty()) {
            Files.writeString(dir.resolve("clearance.txt"), clearance);
            Files.writeString(dir.resolve("floor.tsv"), floor);
        }
        Files.writeString(dir.resolve("overlaps.txt"), overlaps);
        return first;
    }

    private static void stroke(Graphics2D g, int color, float width, int x, int y, int a, int b) {
        g.setColor(new Color(color));
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(x, y, a, b);
    }

    // Rasterise triangles with depth, so a bent arm can wrap around the chest.
    static final class Camera {
        private final int view;
        private Roto roto;
        private final Vector3f offset;
        // A sheet may ask for another look: SKETCH_REAR turns the rear camera (radians round
        // the fighter, 0 is straight behind), SKETCH_ZOOM enlarges, SKETCH_FOLLOW keeps the
        // fighter in the middle of a move that travels far.
        private static final float REAR = number("SKETCH_REAR", StudySword.TURN);
        private static final float ZOOM = number("SKETCH_ZOOM", StudySword.ZOOM);

        private static float number(String name, float otherwise) {
            var value = System.getenv(name);
            return value == null ? otherwise : Float.parseFloat(value);
        }

        private final int[] pixels;
        private final float[] depth = new float[W * H];
        private final int stride;
        private final int left;
        private final boolean chain;

        Camera(BufferedImage image, int view, Vector3f offset, boolean chain, int panel) {
            this.chain = chain;
            this.view = view;
            this.offset = offset;
            pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
            stride = image.getWidth();
            left = REVIEW ? W * (panel % 3) + stride * H * (panel / 3) : W * panel;
            Arrays.fill(depth, Float.NEGATIVE_INFINITY);
        }

        Vector3f project(Vector3f point) {
            if (view == 2) {
                float zoom = (roto == null ? 180 : roto.focal) / Math.max(.08f, -point.z);
                return new Vector3f(W / 2f + zoom * point.x, H / 2f - zoom * point.y, zoom);
            }
            var p = new Vector3f(point).add(offset).sub(0, 9, 0);
            if (CONTACTS && view == 0) {
                float scale = ZOOM * 4.3f;
                return new Vector3f(
                        W / 2f - scale * p.z, 151 + StudySword.DROP + scale * p.y, -p.x);
            }
            if (REVIEW) return ReviewStage.project(p, view, W);
            p.rotateY(view == 4 ? (float) Math.PI : view == 0 ? (float) Math.PI / 2 : REAR)
                    .rotateX(view == 0 ? -.088f : StudySword.TILT);
            float distance = (view == 0 ? 3.4f : StudySword.FAR) / (float) Support.PIXEL;
            if (chain) distance = Math.max(distance, 108);
            float zoom = ZOOM * (view == 0 ? 4.3f : 4.95f) * distance / (distance - p.z);
            if (chain) zoom *= .81f;
            return new Vector3f(W / 2f - zoom * p.x, 151 + StudySword.DROP + zoom * p.y, zoom);
        }

        private void triangle(Vector3f a, Vector3f b, Vector3f c, int rgb) {
            float bx = b.x - a.x, by = b.y - a.y, cx = c.x - a.x, cy = c.y - a.y;
            float det = bx * cy - by * cx;
            if (Math.abs(det) < .001f) return;
            int x0 = Math.max(0, (int) Math.min(a.x, Math.min(b.x, c.x)));
            int y0 = Math.max(0, (int) Math.min(a.y, Math.min(b.y, c.y)));
            int x1 = Math.min(W - 1, (int) Math.max(a.x, Math.max(b.x, c.x)));
            int y1 = Math.min(H - 1, (int) Math.max(a.y, Math.max(b.y, c.y)));
            for (int y = y0; y <= y1; y++)
                for (int x = x0; x <= x1; x++) {
                    float u = ((x - a.x) * cy - (y - a.y) * cx) / det;
                    float v = ((y - a.y) * bx - (x - a.x) * by) / det;
                    if (u < -.0001f || v < -.0001f || u + v > 1.0001f) continue;
                    float z = a.z + u * (b.z - a.z) + v * (c.z - a.z);
                    if (z > depth[y * W + x]) {
                        depth[y * W + x] = z;
                        pixels[y * stride + left + x] = rgb;
                    }
                }
        }

        void face(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int color) {
            var n = new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a)).normalize();
            float light = .65f + .35f * n.dot(new Vector3f(.48f, -.8f, .36f));
            int rgb =
                    view == 3
                            ? 0
                            : (int) ((color >> 16) * light) << 16
                                    | (int) (((color >> 8) & 255) * light) << 8
                                    | (int) ((color & 255) * light);
            if (roto != null) {
                a = roto.eye(a);
                b = roto.eye(b);
                c = roto.eye(c);
                d = roto.eye(d);
            }
            // The own arm starts behind the eye. Clip before dividing by depth.
            if (view == 2 && Math.max(Math.max(a.z, b.z), Math.max(c.z, d.z)) > -.08f) {
                var clipped = new Vector3f[6];
                int count = 0;
                var last = d;
                for (var next : new Vector3f[] {a, b, c, d}) {
                    if ((next.z <= -.08f) != (last.z <= -.08f)) {
                        float u = (-.08f - last.z) / (next.z - last.z);
                        clipped[count++] = project(new Vector3f(last).lerp(next, u));
                    }
                    if (next.z <= -.08f) clipped[count++] = project(next);
                    last = next;
                }
                for (int i = 2; i < count; i++)
                    triangle(clipped[0], clipped[i - 1], clipped[i], rgb);
                return;
            }
            var p = project(a);
            var r = project(c);
            triangle(p, project(b), r, rgb);
            triangle(p, r, project(d), rgb);
        }

        private void join(Vector3f[] a, Vector3f[] b, int color) {
            for (int i = 0; i < 4; i++) {
                int j = (i + 1) % 4;
                face(a[i], b[i], b[j], a[j], color);
            }
        }

        void box(
                Limb part,
                float x,
                float halfWidth,
                float halfDepth,
                float low,
                float high,
                int color) {
            var bend = part.bend();
            Vector3f[] previous = null;
            int last = bend.pieces() + 1;
            for (int i = -1; i <= last; i++) {
                float y = i < 0 ? low : i == last ? high : bend.cut(i);
                if (i >= 0 && i < last && (bend.straight() || y <= low || y >= high)) continue;
                var ring = new Vector3f[4];
                for (int k = 0; k < 4; k++)
                    ring[k] =
                            part.point(
                                    new Vector3f(
                                            x + (k == 1 || k == 2 ? halfWidth : -halfWidth),
                                            y,
                                            k < 2 ? -halfDepth : halfDepth));
                if (previous == null) face(ring[0], ring[1], ring[2], ring[3], color);
                else join(previous, ring, bend.wrist() != null && y > Bend.PALM ? 0xffdbab : color);
                if (i == last) face(ring[3], ring[2], ring[1], ring[0], color);
                previous = ring;
            }
        }

        /** A plate of 12 by 22 pixels held by a handle at its middle, and a boss on its face. */
        void shield(Vector3f fist, Vector3f handle, Vector3f out, float pixel) {
            var across = new Vector3f(handle).cross(out).normalize();
            slab(
                    new Vector3f(fist).fma(2.2f * pixel, out),
                    handle,
                    across,
                    out,
                    11,
                    6,
                    .7f,
                    pixel,
                    0x6f5b46);
            slab(
                    new Vector3f(fist).fma(3.4f * pixel, out),
                    handle,
                    across,
                    out,
                    2.5f,
                    2.5f,
                    .6f,
                    pixel,
                    0xb9c2cc);
            slab(
                    new Vector3f(fist).fma(1.3f * pixel, out),
                    handle,
                    across,
                    out,
                    11,
                    6,
                    .2f,
                    pixel,
                    0x3d3229);
        }

        private void slab(
                Vector3f centre,
                Vector3f up,
                Vector3f across,
                Vector3f out,
                float tall,
                float wide,
                float thick,
                float pixel,
                int color) {
            var v = new Vector3f[8];
            for (int i = 0; i < 8; i++)
                v[i] =
                        new Vector3f(centre)
                                .fma(((i & 1) == 0 ? -tall : tall) * pixel, up)
                                .fma(((i & 2) == 0 ? -wide : wide) * pixel, across)
                                .fma(((i & 4) == 0 ? -thick : thick) * pixel, out);
            int[][] sides = {
                {0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}
            };
            for (var q : sides) face(v[q[0]], v[q[1]], v[q[2]], v[q[3]], color);
        }

        void sword(Vector3f fist, Quaternionf turn, float length, int color) {
            var along = new Quaternionf(turn).rotateX((float) Math.PI / 2);
            for (var part : StudySword.PARTS) {
                var axis =
                        new Limb(
                                along.transform(new Vector3f(0, 0, length * part.across()))
                                        .add(fist),
                                along,
                                Bend.NONE);
                box(
                        axis,
                        0,
                        length * part.thickness() / 2,
                        length * part.width() / 2,
                        length * part.start(),
                        length * part.end(),
                        part.paint() == 2 ? color : StudySword.PAINT[part.paint()]);
            }
        }
    }

    private Vector3f travel(double t) {
        var arc = plan.node(node).stride().ballistic().orElse(null);
        var p = support.art().root().at(arc == null ? t : Math.min(t, arc.launch().tick())).place();
        if (arc != null && t > arc.launch().tick()) {
            var at =
                    arc.position(
                            clock.real(Math.min(t, arc.landing()))
                                    - clock.real(arc.launch().tick()));
            p.add(at.x, at.y, at.z);
        }
        return new Vector3f((float) (mirror ? -p.x : p.x), (float) -p.y, (float) -p.z)
                .mul((float) (1 / Support.PIXEL));
    }

    private Stance pose(double t) {
        return Drawing.body(clip, plan, node, t, mirror);
    }

    // Keep the arms on their sockets, but draw and measure from the model origin.
    private Stance implement(Stance stance, double tick) {
        float slide = Drawing.slide(plan.track(node, "main_grip"), tick);
        if (slide == 0) return stance;
        var hand = stance.main();
        var origin = new Vector3f(hand.fist()).fma((float) (-slide / Support.PIXEL), hand.blade());
        return stance.hands(new Stance.Hand(origin, hand.elbow(), hand.weapon()), stance.other());
    }

    private Vector3f tip(Stance stance) {
        return tip(stance.main());
    }

    private Vector3f tip(Stance.Hand hand) {
        return new Vector3f(hand.fist()).fma((float) (length / Support.PIXEL), hand.blade());
    }

    /** For a study implement with a head: the least room on every eighth tick, and when. */
    private String clear;

    /** Pixels between the body's boxes and a box on the implement, or under 0 by how deep. */
    private static float room(
            Stance stance, Stance.Solved body, float[] box, boolean arms, String[] part) {
        var back = new Quaternionf(stance.main().weapon()).rotateX((float) Math.PI / 2).conjugate();
        var fist = stance.main().fist();
        Object[][] parts = {
            {"head", new Limb(body.neck(), body.head(), Bend.NONE), 0f, 4f, 4f, -8f, 0f},
            {"trunk", new Limb(body.neck(), body.chest(), body.waist()), 0f, 4f, 2f, 0f, 12f},
            {"weapon leg", body.mainLeg(), 0f, 2f, 2f, 0f, 12f},
            {"other leg", body.otherLeg(), 0f, 2f, 2f, 0f, 12f},
            {"weapon arm", body.main(), 0f, 2f, 2f, -2f, 10f},
            {"other arm", body.other(), 0f, 2f, 2f, -2f, 10f}
        };
        float least = Float.MAX_VALUE;
        for (int i = 0; i < (arms ? 6 : 4); i++) {
            var limb = (Limb) parts[i][1];
            float x = (float) parts[i][2], w = (float) parts[i][3], d = (float) parts[i][4];
            float low = (float) parts[i][5], high = (float) parts[i][6];
            for (float a = -w; a <= w; a++)
                for (float y = low; y <= high; y++)
                    for (float b = -d; b <= d; b++) {
                        var p = back.transform(limb.point(new Vector3f(x + a, y, b)).sub(fist));
                        // Thickness, along and across, as the implement's boxes are drawn.
                        float dx = Math.abs(p.x) - box[3];
                        float dy = Math.max(box[0] - p.y, p.y - box[1]);
                        float dz = Math.abs(p.z) - box[2];
                        float out =
                                new Vector3f(Math.max(dx, 0), Math.max(dy, 0), Math.max(dz, 0))
                                        .length();
                        // Inside, count how deep in the body the point lies as well: without it
                        // the reading stops at the box's own half thickness.
                        float inner =
                                Math.min(
                                        Math.min(w - Math.abs(a), d - Math.abs(b)),
                                        Math.min(y - low, high - y));
                        float far = out > 0 ? out : Math.max(dx, Math.max(dy, dz)) - inner;
                        if (far < least) {
                            least = far;
                            part[0] = (String) parts[i][0];
                        }
                    }
        }
        return least;
    }

    private final StringBuilder contacts = new StringBuilder();

    private void clearance() {
        var study = StudySword.STUDY;
        if (study == null || study.head() == null) return;
        float body = Float.MAX_VALUE, shaft = Float.MAX_VALUE, floor = Float.MAX_VALUE;
        double bodyAt = 0, shaftAt = 0, floorAt = 0;
        String bodyPart = "", shaftPart = "";
        var rows = new StringBuilder();
        for (double t = 0; t <= clip.ticks(); t += .125) {
            var stance = pose(t);
            var solved = stance.solve(mirror ? -1 : 1, false, false);
            stance = implement(stance, t);
            String[] part = {""};
            float now = room(stance, solved, study.head(), true, part);
            if (now < body) {
                body = now;
                bodyAt = t;
                bodyPart = part[0];
            }
            float haft = room(stance, solved, study.haft(), false, part);
            if (haft < shaft) {
                shaft = haft;
                shaftAt = t;
                shaftPart = part[0];
            }
            var along = new Quaternionf(stance.main().weapon()).rotateX((float) Math.PI / 2);
            float low = Float.MAX_VALUE;
            float[] h = study.head();
            for (int i = 0; i < 8; i++) {
                var corner =
                        along.transform(
                                        new Vector3f(
                                                (i & 1) == 0 ? -h[3] : h[3],
                                                (i & 2) == 0 ? h[0] : h[1],
                                                (i & 4) == 0 ? -h[2] : h[2]))
                                .add(stance.main().fist());
                low = Math.min(low, 24 - corner.y - travel(t).y);
            }
            if (quiet || !live("main", t - plan.node(node).from())) {
                contacts.append(node).append('\t').append(t).append('\t').append(low).append('\n');
            }
            if (low < floor) {
                floor = low;
                floorAt = t;
            }
            if (t * 4 == Math.rint(t * 4))
                rows.append(String.format(java.util.Locale.ROOT, " %.2f:%.1f:%.1f", t, now, low));
        }
        clear =
                String.format(
                        java.util.Locale.ROOT,
                        " head %.2f %s %.3f haft %.2f %s %.3f floor %.2f %.3f rows%s",
                        body,
                        bodyPart.replace(' ', '_'),
                        bodyAt,
                        shaft,
                        shaftPart.replace(' ', '_'),
                        shaftAt,
                        floor,
                        floorAt,
                        rows);
    }

    private void check(StringBuilder overlaps) {
        boolean main = false, other = false;
        clearance();
        if (clear != null) return; // Haft studies report overlaps with the pictures.
        for (double t = 0; t <= clip.ticks(); t += .125) {
            var stance = pose(t);
            var body = stance.solve(mirror ? -1 : 1, false, false);
            var hands =
                    pair
                            ? new Stance.Hand[] {stance.main(), stance.other()}
                            : new Stance.Hand[] {stance.main()};
            for (var hand : hands) {
                boolean right = hand == stance.main();
                if (right ? main : other) continue;
                var point = hand.fist();
                var end = tip(hand);
                // Approximate the trunk by a capsule. Ignore the fist itself.
                bladeSamples:
                for (int i = 2; i <= 16; i++) {
                    var blade = new Vector3f(point).lerp(end, i / 16f);
                    for (int j = 0; j <= 8; j++) {
                        var centre = new Vector3f(body.hips()).lerp(body.neck(), j / 8f);
                        if (blade.distance(centre) < 3) {
                            overlaps.append(node)
                                    .append(right ? " blade" : " left blade")
                                    .append(" near torso at tick ")
                                    .append(t)
                                    .append('\n');
                            if (right) main = true;
                            else other = true;
                            break bladeSamples;
                        }
                    }
                }
            }
        }
    }

    private final Drawing.Plant right = new Drawing.Plant();
    private final Drawing.Plant left = new Drawing.Plant();

    private Stance shifted(Stance stance, double t) {
        var shift = Drawing.place(support, clip, t, mirror);
        return stance.on(new Vector3f(stance.hips()).add(shift), stance.pelvis(), stance.head())
                .feet(
                        stance.mainFoot().moved(shift.x, shift.y, shift.z),
                        stance.otherFoot().moved(shift.x, shift.y, shift.z));
    }

    private Stance.Solved solve(Stance stance, double t) {
        return solve(shifted(stance, t), t, travel(t), right, left, null, null, 0);
    }

    private Stance.Solved solve(
            Stance stance,
            double t,
            Vector3f offset,
            Drawing.Plant right,
            Drawing.Plant left,
            Pickup pickup,
            Playing.Now now,
            double time) {
        float scale = (float) (1 / Support.PIXEL);
        var back = new Matrix4f().translation(0, 24, 0).scale(scale, -scale, -scale);
        var feet = new Vec3(offset.x / scale, -offset.y / scale, -offset.z / scale);
        var stand = new Stand(feet, 0, 0);
        stance =
                stance.feet(
                        right.place(
                                support,
                                "right",
                                t,
                                mirror,
                                stand,
                                feet,
                                back,
                                p -> true,
                                stance.mainFoot()),
                        left.place(
                                support,
                                "left",
                                t,
                                mirror,
                                stand,
                                feet,
                                back,
                                p -> true,
                                stance.otherFoot()));
        var solved =
                stance.solve(
                        mirror ? -1 : 1,
                        false,
                        plan.track(node, Graph.Side.OFF.track()) != null,
                        right.edge(),
                        left.edge());
        if (pickup != null) {
            if (now.weight() == 1) pickup.body.shown(time, stance);
            solved = pickup.solve(now, time, solved);
            if (pair && pickup.approach == 0 && now.weight() < .25) {
                float built = (float) (4 * now.weight());
                int side = mirror ? -1 : 1;
                solved =
                        new Stance.Solved(
                                new Vector3f(solved.neck()).mul(built),
                                new Quaternionf().slerp(solved.chest(), built),
                                solved.waist(),
                                solved.head(),
                                idleArm(side).mix(solved.main(), built),
                                idleArm(-side).mix(solved.other(), built),
                                idleLeg(side).mix(solved.mainLeg(), built),
                                idleLeg(-side).mix(solved.otherLeg(), built),
                                solved.hips(),
                                solved.followed());
            }
        }
        right.solved(solved.mainLeg());
        left.solved(solved.otherLeg());
        return solved;
    }

    private BufferedImage frame(
            double t, String name, boolean sheet, Stance stance, Stance.Solved solved) {
        return frame(t, name, sheet, stance, solved, null, travel(t));
    }

    private BufferedImage frame(
            double t,
            String name,
            boolean sheet,
            Stance stance,
            Stance.Solved solved,
            ArrayDeque<Vector3f> trail,
            Vector3f root) {
        int views = REVIEW ? 6 : sheet ? 4 : 3;
        var image =
                new BufferedImage(
                        W * (REVIEW ? 3 : views), REVIEW ? H * 2 : H, BufferedImage.TYPE_INT_RGB);
        var offset =
                trail != null || System.getenv("SKETCH_FOLLOW") != null
                        ? new Vector3f()
                        : travel(t).sub(travel(clip.ticks()).mul(.5f));
        boolean main = live("main", t);
        int color = !quiet && main ? LIVE : STEEL;
        int second = !quiet && live("off", t) ? LIVE : STEEL;
        var plate = carried(t);
        var base = image.createGraphics();
        int side = mirror ? -1 : 1;
        for (int view = 0; view < views; view++) {
            var g =
                    (Graphics2D)
                            base.create(
                                    W * (REVIEW ? view % 3 : view),
                                    REVIEW ? H * (view / 3) : 0,
                                    W,
                                    H);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(!REVIEW && view == 3 ? 0xe4e8ea : 0x192433));
            g.fillRect(1, 1, W - 2, H - 2);
            boolean front = view == 2 && trail != null;
            int angle = REVIEW ? ReviewStage.ANGLES[view] : front ? 4 : view;
            var c = new Camera(image, angle, offset, trail != null, view);
            if (REVIEW) ReviewStage.draw(c, angle, root);
            if (angle == 2) {
                stroke(g, 0x779098, 1, W / 2 - 5, H / 2, W / 2 + 5, H / 2);
                stroke(g, 0x779098, 1, W / 2, H / 2 - 5, W / 2, H / 2 + 5);
                var hands = Drawing.own(clip, t, mirror);
                boolean derived = hands == null;
                if (derived) {
                    var eyes =
                            BodyEyes.sample(
                                    clip,
                                    plan.paths().get(node),
                                    support,
                                    t,
                                    mirror,
                                    length,
                                    H / 360f,
                                    (float) W / H);
                    hands = new OwnHold[] {eyes.main(), eyes.other()};
                }
                for (int i = 0; i < 2; i++) {
                    int arm = i == 0 ? side : -side;
                    var sleeve =
                            derived
                                    ? OwnArm.bent(hands[i], arm, side, false)
                                    : hands[i].arm(arm, false);
                    for (var quad : sleeve.quads()) {
                        if (!quad.skin()) continue;
                        var v = quad.corners();
                        c.face(v[0], v[1], v[2], v[3], i == 0 ? MAIN : FREE);
                    }
                }
                float slide = Drawing.slide(plan.track(node, "main_grip"), t);
                var origin = new Vector3f(hands[0].fist()).fma(-slide, hands[0].blade());
                c.sword(origin, hands[0].weapon(), derived ? length : length * .8f / .9375f, color);
                if (pair)
                    c.sword(
                            hands[1].fist(),
                            hands[1].weapon(),
                            derived ? length : length * .8f / .9375f,
                            second);
                // Model axes are left, down, back. The own view is right, up, back.
                if (plate != null)
                    c.shield(
                            hands[1].fist(),
                            new Vector3f(-plate[0].x, -plate[0].y, plate[0].z),
                            new Vector3f(-plate[1].x, -plate[1].y, plate[1].z),
                            .05f);
            } else {
                // This line marks the ground even while the root is airborne.
                int floor = Math.round(c.project(new Vector3f(0, 24 - root.y, 0)).y);
                if (!REVIEW) stroke(g, view == 3 ? 0xb9c0c6 : 0x516277, 1, 0, floor, W, floor);
                if (trail != null && !REVIEW) {
                    // Marks a block apart make travel readable under a following camera.
                    float block = (float) (1 / Support.PIXEL);
                    float step = (view == 0 ? root.z : root.x) % block;
                    for (int mark = -6; mark <= 6; mark++) {
                        float at = mark * block - step;
                        var foot =
                                c.project(
                                        new Vector3f(
                                                view == 0 ? 0 : at,
                                                24 - root.y,
                                                view == 0 ? at : 0));
                        stroke(
                                g,
                                0x516277,
                                2,
                                (int) foot.x,
                                (int) foot.y,
                                (int) foot.x,
                                (int) foot.y + 5);
                    }
                    var last = c.project(head(stance));
                    for (var point : trail) {
                        var dot = c.project(new Vector3f(point).sub(root));
                        stroke(
                                g,
                                0x63cfc3,
                                2,
                                (int) last.x,
                                (int) last.y,
                                (int) dot.x,
                                (int) dot.y);
                        last = dot;
                    }
                } else if (!REVIEW && view != 3)
                    for (int i = 1; i <= 8 && t >= i * .125; i++) {
                        double past = t - i * .125;
                        var dot =
                                c.project(
                                        tip(implement(pose(past), past))
                                                .add(travel(past))
                                                .sub(travel(t)));
                        g.setColor(new Color(0x70989b));
                        g.fillOval((int) dot.x, (int) dot.y, 4, 4);
                        if (pair) {
                            dot =
                                    c.project(
                                            tip(pose(past).other())
                                                    .add(travel(past))
                                                    .sub(travel(t)));
                            g.setColor(new Color(0x9b8a70));
                            g.fillOval((int) dot.x, (int) dot.y, 4, 4);
                        }
                    }
                if (view != 3 && System.getenv("SLOP_FREE_ARM") != null) {
                    // The way of the empty fist through the whole move: bright behind, dim ahead.
                    for (double s = 0; s <= clip.ticks(); s += .25) {
                        var dot =
                                c.project(
                                        new Vector3f(pose(s).other().fist())
                                                .add(travel(s))
                                                .sub(travel(t)));
                        g.setColor(new Color(s <= t ? FREE : 0x8a4a78));
                        g.fillOval((int) dot.x - 1, (int) dot.y - 1, 3, 3);
                    }
                }
                figure(c, stance, solved, t, color, second);
            }
            if (CONTACTS && view < 2) {
                if (right.edge() != 0)
                    dot(g, c.project(solved.mainLeg().point(new Vector3f(0, 12, right.edge()))));
                if (left.edge() != 0)
                    dot(g, c.project(solved.otherLeg().point(new Vector3f(0, 12, left.edge()))));
                String pin = HaftPlant.active(support.art().cosmetic(), t);
                if (pin != null && pin.startsWith("pin_head_"))
                    dot(g, c.project(head(implement(stance, t))));
            }
            if (REVIEW) {
                ReviewStage.caption(g, view, name, t, root, W, H);
                g.dispose();
                continue;
            }
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
            int label = color == LIVE || second == LIVE ? LIVE : STEEL;
            g.setColor(new Color(view == 3 ? INK : label));
            g.drawString(
                    switch (view) {
                        case 0 -> name + "  /  SIDE  /  " + t + " t";
                        case 1 -> "REAR  /  " + (mirror ? "LEFT" : "RIGHT");
                        case 2 -> (front ? "FRONT  /  " : "EYE  /  ") + t + " t";
                        default -> "SILHOUETTE   /   " + t + " t";
                    },
                    12,
                    22);
            g.dispose();
        }
        base.dispose();
        return image;
    }

    private void figure(
            Camera c, Stance stance, Stance.Solved solved, double t, int color, int second) {
        int side = mirror ? -1 : 1;
        var plate = carried(t);
        c.box(new Limb(solved.neck(), solved.head(), Bend.NONE), 0, 4, 4, -8, 0, 0xe2eaf5);
        c.box(new Limb(solved.neck(), solved.chest(), solved.waist()), 0, 4, 2, 0, 12, 0x98aaca);
        c.box(solved.main(), -side, 2, 2, -2, 10, MAIN);
        c.box(solved.other(), side, 2, 2, -2, 10, FREE);
        c.box(solved.mainLeg(), 0, 2, 2, 0, 12, 0xbd594a);
        c.box(solved.otherLeg(), 0, 2, 2, 0, 12, 0x5085af);
        c.sword(
                implement(stance, t).main().fist(),
                stance.main().weapon(),
                length / (float) Support.PIXEL,
                color);
        if (pair)
            c.sword(
                    stance.other().fist(),
                    stance.other().weapon(),
                    length / (float) Support.PIXEL,
                    second);
        if (plate != null)
            c.shield(solved.other().point(new Vector3f(side, 9, 0)), plate[0], plate[1], 1);
    }

    private void overlay(Roto roto, Stance pose, Stance.Solved solved, double tick, Vector3f root)
            throws IOException {
        var image = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        var camera = new Camera(image, 2, new Vector3f(), true, 0);
        camera.roto = roto;
        roto.begin(root);
        figure(camera, pose, solved, tick, STEEL, STEEL);
        roto.mark("head", solved.head().transform(new Vector3f(0, -4, 0)).add(solved.neck()));
        roto.mark("grip", pose.main().fist());
        roto.mark("other", pose.other().fist());
        roto.mark("tip", tip(implement(pose, tick)));
        if (pair) roto.mark("other_tip", tip(pose.other()));
        roto.mark("main_foot", solved.mainLeg().point(new Vector3f(0, 12, 0)));
        roto.mark("other_foot", solved.otherLeg().point(new Vector3f(0, 12, 0)));
        roto.finish(image, camera.depth, tick, node);
    }

    private static void dot(Graphics2D g, Vector3f point) {
        g.setColor(new Color(LIVE));
        g.fillOval(Math.round(point.x) - 3, Math.round(point.y) - 3, 6, 6);
    }

    private Vector3f head(Stance stance) {
        if (StudySword.STUDY == null) return tip(stance);
        var head = StudySword.STUDY.head();
        return new Vector3f(stance.main().fist())
                .fma((head[0] + head[1]) * .5f, stance.main().blade());
    }

    private static ByteBuffer buffer() {
        return ByteBuffer.allocate(W * 3 * H * 4 * (REVIEW ? 2 : 1)).order(ByteOrder.LITTLE_ENDIAN);
    }

    private static Process encoder(Path film, int rate) throws IOException {
        return new ProcessBuilder(
                        System.getenv().getOrDefault("FFMPEG", "ffmpeg"),
                        "-loglevel",
                        "error",
                        "-y",
                        "-f",
                        "rawvideo",
                        "-pixel_format",
                        "bgr0",
                        "-video_size",
                        3 * W + "x" + (REVIEW ? H * 2 : H),
                        "-framerate",
                        Integer.toString(rate),
                        "-i",
                        "-",
                        "-threads",
                        "2",
                        "-preset",
                        "veryfast",
                        "-pix_fmt",
                        "yuv420p",
                        film.toString())
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .start();
    }

    /** A continuous pair of histories, including the constrained result of each frame. */
    static final class Pickup {
        final Inertia<Stance> body = new Inertia<>(Stance::mended);
        final Inertia<Stance.Solved> joints = new Inertia<>(Stance.Solved::shifted);
        final Drawing.Plant right = new Drawing.Plant();
        final Drawing.Plant left = new Drawing.Plant();
        final Playing playing;
        int approach;

        Pickup(java.util.function.ToDoubleFunction<Run> limit) {
            playing = new Playing(limit);
        }

        Stance pose(Playing.Now now, double time, Stance drawing, boolean planted, boolean haft) {
            Inertia.Shift<Stance> blend = planted ? Stance::caught : Stance::mended;
            if (haft) blend = (at, from, to, amount) -> at.catchHaft(from, to, amount, planted);
            return body.at(approach + now.change(), time, playing.blendEnd(), drawing, blend);
        }

        Stance.Solved solve(Playing.Now now, double time, Stance.Solved solved) {
            var continued =
                    joints.at(
                            approach + now.change(),
                            time,
                            playing.blendEnd(),
                            solved,
                            Stance.Solved::shifted);
            if (!now.locksHands(time)) return continued;
            joints.shown(time, solved);
            return solved;
        }
    }

    private Run visit(int action, double time, double start) {
        var ask = new Ask(plan.id(), SPEED, 1, 1, mirror, java.util.Set.of(), Steering.NONE);
        var timing = new Timing(clock.file(), clock.real().stream().map(t -> t - start).toList());
        return new Run(
                action,
                plan,
                ask,
                node,
                -1,
                StepWay.NONE,
                time,
                0,
                0,
                timing,
                null,
                false,
                1,
                false);
    }

    private static void landmark(StringBuilder row, Vector3f p) {
        row.append('\t').append(p.x).append('\t').append(24 - p.y).append('\t').append(-p.z);
    }

    private static StringBuilder header() {
        return new StringBuilder(
                "visit\ttick\tneck_x\tneck_y\tneck_z\tmain_x\tmain_y\tmain_z\toff_x\toff_y\toff_z\n");
    }

    private static Pickup pickup(Map<String, Preview> cells) {
        return new Pickup(run -> {
            var art = cells.get(run.node()).support.art();
            var limit = art.cosmetic().get("blend_end");
            if (limit != null) return run.time(limit - run.part().from()) - run.start();
            return run.plan().profile().rules().orElseThrow().binding().stance().rows().isEmpty()
                    ? Double.POSITIVE_INFINITY
                    : Playing.INTO;
        });
    }

    private static void record(
            StringBuilder samples, int visit, double tick, Stance.Solved solved, boolean mirror) {
        samples.append(visit).append('\t').append(tick);
        landmark(samples, solved.neck());
        int side = mirror ? -1 : 1;
        landmark(samples, solved.main().point(new Vector3f(-side, 9, 0)));
        landmark(samples, solved.other().point(new Vector3f(side, 9, 0)));
        samples.append('\n');
    }

    // Approximate the relaxed two-item stance at rest. Idle sway belongs to the client.
    private static Limb idleArm(int side) {
        var turn = new Quaternionf().rotationZYX(.05f * side, 0, -(float) Math.PI / 10);
        return new Limb(new Vector3f(-5 * side, 2, 0), turn, Bend.NONE);
    }

    private static Limb idleLeg(int side) {
        return new Limb(new Vector3f(-1.9f * side, 12, 0), new Quaternionf(), Bend.NONE);
    }

    private static Stance idle(int side) {
        var q = new Quaternionf();
        return new Stance(
                new Vector3f(0, 12, 0),
                q,
                q,
                q,
                Stance.hand(idleArm(side), -side, q),
                Stance.hand(idleArm(-side), side, q),
                Stance.foot(idleLeg(side)),
                Stance.foot(idleLeg(-side)));
    }

    private Stance pickupPose(Pickup pickup, Playing.Now now, double time) {
        double tick = now.tick();
        var shown =
                pickup.pose(
                        now,
                        time,
                        shifted(pose(tick), tick),
                        !support.art().freeFeet(tick),
                        Drawing.halfTurn(support));
        return pair && now.weight() < 1 && pickup.approach == 0
                ? idle(mirror ? -1 : 1).mix(shown, (float) now.weight())
                : shown;
    }

    /** Replay the render cadence of a buffered take. Never read the measured joints. */
    private static void replay(Map<String, Preview> cells, Path trace, Path output)
            throws IOException, InterruptedException {
        var encoder = encoder(output.resolveSibling("replay.mp4"), 60);
        var bytes = buffer();
        var trail = new ArrayDeque<Vector3f>();
        var pickup = pickup(cells);
        var samples = header();
        var origin = new Vector3f();
        int visit = -1;
        double previous = -1;
        Preview last = null;
        try (var stream = encoder.getOutputStream()) {
            for (String line : Files.readAllLines(trace)) {
                var frame = JsonParser.parseString(line).getAsJsonObject();
                if (!frame.has("clipTick")) continue;
                double time = frame.get("t").getAsDouble();
                double tick = frame.get("clipTick").getAsDouble();
                var p = cells.get(frame.get("node").getAsString());
                if (p == null) throw new IOException("trace node missing from table");
                if (tick == 0 && last == null) continue;
                if (p != last || tick < previous - 1) {
                    if (last != null) origin.add(last.travel(previous));
                    double start = time - p.clock.real(tick);
                    if (Math.abs(start - Math.rint(start)) < .0001) start = Math.rint(start);
                    var run = p.visit(++visit, start, 0);
                    pickup.playing.tick((long) Math.floor(time) + 1, run, false);
                    last = p;
                }
                previous = tick;
                var now = pickup.playing.at(time);
                double t = now.tick();
                var pose = p.pickupPose(pickup, now, time);
                var solved =
                        p.solve(
                                pose,
                                t,
                                p.travel(t).add(origin),
                                pickup.right,
                                pickup.left,
                                pickup,
                                now,
                                time);
                record(samples, visit, tick, solved, p.mirror);
                var root = p.travel(t).add(origin);
                int count = frame.get("pictures").getAsInt();
                if (count > 0) {
                    var image = p.frame(t, p.node, false, pose, solved, trail, root);
                    bytes.asIntBuffer()
                            .put(((DataBufferInt) image.getRaster().getDataBuffer()).getData());
                    for (int j = 0; j < count; j++) stream.write(bytes.array());
                }
                trail.addFirst(p.head(pose).add(root));
                if (trail.size() > 8) trail.removeLast();
            }
        } finally {
            encoder.waitFor();
        }
        if (encoder.exitValue() != 0) throw new IOException("ffmpeg failed");
        Files.writeString(output, samples);
    }

    /** A buffered route on clear ground. Keep the last displayed pose and world-space trail. */
    private static void chain(Map<String, Preview> cells, String[] args)
            throws IOException, InterruptedException {
        var roto = args[2].equals("--roto") ? new Roto(Path.of(args[0]), W, H) : null;
        var encoder = roto == null ? encoder(Path.of(args[0], "chain.mp4"), 80) : null;
        var bytes = buffer();
        var trail = new ArrayDeque<Vector3f>();
        var origin = new Vector3f();
        var samples = header();
        var pickup = pickup(cells);
        double elapsed = 0;
        double next = 0;
        try (var stream = encoder == null ? null : encoder.getOutputStream()) {
            for (int i = 4; i < args.length; i += 3) {
                var p = cells.get(args[i]);
                var clock = p.clock;
                double entry = Double.parseDouble(args[i + 1]);
                double end = Double.parseDouble(args[i + 2]);
                double start = clock.real(entry);
                double duration = clock.real(end) - start;
                var run = p.visit(i, elapsed, start);
                pickup.playing.tick((long) Math.floor(elapsed) + 1, run, false);
                if (roto == null && REVIEW && i == 4) {
                    pickup.approach = 1;
                    var approach = new ReviewStage.Approach(p.node);
                    for (int frame = 0; frame < approach.frames(); frame++) {
                        var pose = approach.step(p.pose(entry), frame);
                        var image =
                                p.frame(
                                        entry,
                                        approach.name(),
                                        false,
                                        pose,
                                        pose.solve(1, false, false),
                                        trail,
                                        origin);
                        bytes.asIntBuffer()
                                .put(((DataBufferInt) image.getRaster().getDataBuffer()).getData());
                        stream.write(bytes.array());
                        origin.z -= approach.advance();
                        double time = (frame - approach.frames()) * .25;
                        pickup.body.at(0, time, 0, pose, Stance::mended);
                        pickup.joints.at(
                                0, time, 0, pose.solve(1, false, false), Stance.Solved::shifted);
                    }
                }
                origin.sub(p.travel(entry));
                for (; next < duration; next += .25) {
                    double time = elapsed + next;
                    var now = pickup.playing.at(time);
                    double tick = now.tick();
                    var pose = p.pickupPose(pickup, now, time);
                    var root = p.travel(tick).add(origin);
                    var solved =
                            p.solve(pose, tick, root, pickup.right, pickup.left, pickup, now, time);
                    if (roto != null) {
                        if (roto.sample()) p.overlay(roto, pose, solved, tick, root);
                        if (roto.done()) return;
                        continue;
                    }
                    record(samples, (i - 4) / 3, tick, solved, p.mirror);
                    var image = p.frame(tick, p.node, false, pose, solved, trail, root);
                    bytes.asIntBuffer()
                            .put(((DataBufferInt) image.getRaster().getDataBuffer()).getData());
                    stream.write(bytes.array());
                    trail.addFirst(p.head(pose).add(root));
                    if (trail.size() > 8) trail.removeLast();
                }
                origin.add(p.travel(end));
                elapsed += duration;
                next -= duration;
            }
        } finally {
            if (encoder != null) encoder.waitFor();
        }
        if (roto != null) throw new IOException("reference extends past the chain");
        if (encoder.exitValue() != 0) throw new IOException("ffmpeg failed");
        Files.writeString(Path.of(args[0], "chain.tsv"), samples);
    }

    // The sword exchange needs the actual solved limbs, before projection.
    private Map<String, double[]> probes(double tick, Stance stance, Stance.Solved solved) {
        var points = new HashMap<String, double[]>();
        var root = support.art().root().at(tick).place();
        for (var hand : Graph.Side.values()) {
            var fist = SupportBake.fist(clip, hand, tick).add(root);
            points.put(hand == Graph.Side.MAIN ? "packed_right" : "packed_left", xyz(fist));
        }
        support.feet()
                .forEach((name, foot) ->
                        points.put("packed_" + name, xyz(foot.at(tick).place().add(root))));
        var hand = implement(stance, tick).main();
        var guard =
                hand.weapon()
                        .transform(new Vector3f(0, .215f, .2f))
                        .mul(length / (float) Support.PIXEL)
                        .add(hand.fist());
        points.put("grip", world(hand.fist(), root));
        points.put("guard", world(guard, root));
        points.put("tip", world(tip(hand), root));
        points.put("right", world(Skeleton.fist(solved.main(), -1), root));
        points.put("left", world(Skeleton.fist(solved.other(), 1), root));
        points.put("hips", world(solved.hips(), root));
        for (int z : new int[] {-2, 2}) {
            String part = z < 0 ? "_toe" : "_heel";
            points.put("right" + part, world(solved.mainLeg().point(new Vector3f(0, 12, z)), root));
            points.put("left" + part, world(solved.otherLeg().point(new Vector3f(0, 12, z)), root));
        }
        return points;
    }

    private static double[] xyz(Vector3d p) {
        return new double[] {p.x, p.y, p.z};
    }

    private static double[] world(Vector3f p, Vector3d root) {
        return xyz(new Vector3d(p.x, 24 - p.y, -p.z).mul(Support.PIXEL).add(root));
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        var cells = new HashMap<String, Preview>();
        var preview =
                validate(
                        Path.of(args[0]),
                        Boolean.parseBoolean(args[1]),
                        StudySword.length(Float.parseFloat(args[3])),
                        cells);
        if (args[2].equals("--replay")) {
            replay(cells, Path.of(args[4]), Path.of(args[0], "replay.tsv"));
            return;
        }
        if (args[2].equals("--chain") || args[2].equals("--roto")) {
            chain(cells, args);
            return;
        }
        var dir = preview.dir;
        StudySword.write(dir.resolve("assets"), preview.length);
        if (args[2].isEmpty()) return;
        double[] times =
                preview.plan.node(preview.node).blows().stream()
                        .flatMapToDouble(b ->
                                java.util.stream.DoubleStream.of(
                                        b.at().first(),
                                        b.contact().orElse((b.at().first() + b.at().end()) / 2),
                                        b.at().end()))
                        .toArray();
        if (times.length == 0) {
            double end = preview.plan.node(preview.node).ticks();
            times = new double[] {0, end / 2, end};
        }
        // Any number of beats may follow the length: one row of the sheet each.
        if (args.length > 4) {
            times = new double[args.length - 4];
            for (int i = 0; i < times.length; i++) times[i] = Double.parseDouble(args[i + 4]);
        }
        var sheet = new BufferedImage(W * 4, H * times.length, BufferedImage.TYPE_INT_RGB);
        var g = sheet.createGraphics();
        var encoder = encoder(dir.resolve("quarter.mp4"), 20);
        boolean probe = System.getenv("SKETCH_SWORD_PROBES") != null;
        var samples = new ArrayList<Map<String, double[]>>();
        var bytes = buffer();
        try (var stream = encoder.getOutputStream()) {
            for (int i = 0; i <= preview.clip.ticks() * 4; i++) {
                double tick = i * .25;
                var stance = preview.pose(tick);
                var solved = preview.solve(stance, tick);
                if (probe) samples.add(preview.probes(tick, stance, solved));
                var frame = preview.frame(tick, args[2], false, stance, solved);
                bytes.asIntBuffer()
                        .put(((DataBufferInt) frame.getRaster().getDataBuffer()).getData());
                stream.write(bytes.array());
                for (int j = 0; j < times.length; j++) {
                    double t = times[j];
                    if (t >= tick && t < tick + .25) {
                        var sample = t == tick ? stance : preview.pose(t);
                        var body = t == tick ? solved : preview.solve(sample, t);
                        g.drawImage(preview.frame(t, args[2], true, sample, body), 0, H * j, null);
                    }
                }
            }
        } finally {
            g.dispose();
            encoder.waitFor();
        }
        if (encoder.exitValue() != 0) throw new IOException("ffmpeg failed");
        if (probe) Files.writeString(dir.resolve("preview.json"), new Gson().toJson(samples));
        ImageIO.write(sheet, "png", dir.resolve("sheet.png").toFile());
    }
}
