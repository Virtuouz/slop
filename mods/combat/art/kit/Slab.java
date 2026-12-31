package io.github.virtuouz.slop.combat.impl.clip;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The rehearsal of a weapon held in two hands on one shaft: checks the packed trial as the game
 * binds it, puts both fists on their sockets, and draws the flat of the blade with its real outline
 * over a floor it may rest on but not enter.
 *
 * <p>Arguments: the trial's folder and a job file {@code {outline, thick, haft, jobs:[{graph, node,
 * ticks, air, target, name, out}]}}. Each job draws one row of pictures per tick: side, rear
 * three-quarter at eight blocks, and the black silhouette. It also writes the solved body of every
 * quarter tick beside the picture, as numbers.
 */
public final class Slab {
    /** 1 looks from behind the off shoulder, -1 from behind the weapon's: a job's flank. */
    private static float flank = 1;

    private static final int W = 360;
    private static final int H = 272;
    private static final float PX = (float) Support.PIXEL;

    private final Clip clip;
    private final Plan plan;
    private final Support support;
    private final String node;
    private final double[][] outline;
    private final float thick;
    private final double[] haft;
    private final Drawing.Plant right = new Drawing.Plant();
    private final Drawing.Plant left = new Drawing.Plant();

    private Slab(Clip clip, Plan plan, Support support, String node, JsonObject spec) {
        this.clip = clip;
        this.plan = plan;
        this.support = support;
        this.node = node;
        outline = new Gson().fromJson(spec.get("outline"), double[][].class);
        thick = spec.get("thick").getAsFloat();
        haft = new Gson().fromJson(spec.get("haft"), double[].class);
    }

    private static <T> T read(Path dir, String file, Codec<T> codec) throws IOException {
        var path = dir.resolve("data/sketch/slop_combat/" + file + ".json");
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(path)))
                .getOrThrow();
    }

    /** Depth-tested triangles, as the one-handed preview draws them. */
    private static final class Camera {
        private final int view;
        private final Vector3f offset;
        private final int[] pixels;
        private final float[] depth = new float[W * H];
        private final int stride;
        private final int left;
        private final int top;

        Camera(BufferedImage image, int view, int row, Vector3f offset) {
            this.view = view;
            this.offset = offset;
            pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
            stride = image.getWidth();
            left = W * view;
            top = H * row;
            Arrays.fill(depth, Float.NEGATIVE_INFINITY);
        }

        Vector3f project(Vector3f point) {
            var p = new Vector3f(point).add(offset).sub(0, 9, 0);
            p.rotateY(view == 0 ? (float) Math.PI / 2 : -.72f * flank)
                    .rotateX(view == 0 ? -.088f : -.15f);
            float distance = (view == 0 ? 5.5f : 8f) / PX;
            float zoom = (view == 0 ? 2.75f : 3.1f) * distance / (distance - p.z);
            return new Vector3f(W / 2f - zoom * p.x, 176 + zoom * p.y, zoom);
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
                        pixels[(top + y) * stride + left + x] = rgb;
                    }
                }
        }

        void face(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int color) {
            var n = new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a));
            if (n.lengthSquared() > 0) n.normalize();
            float light = .65f + .35f * Math.abs(n.dot(new Vector3f(.48f, -.8f, .36f)));
            int rgb =
                    view == 2
                            ? 0
                            : (int) ((color >> 16) * light) << 16
                                    | (int) (((color >> 8) & 255) * light) << 8
                                    | (int) ((color & 255) * light);
            var p = project(a);
            var r = project(c);
            triangle(p, project(b), r, rgb);
            triangle(p, r, project(d), rgb);
        }

        void box(Limb part, float x, float hw, float hd, float low, float high, int color) {
            var bend = part.bend();
            Vector3f[] previous = null;
            for (int i = -1; i <= 6; i++) {
                float y = i < 0 ? low : i == 6 ? high : bend.joint() + Bend.HALF * (2f * i / 5 - 1);
                if (i >= 0 && i < 6 && (bend.straight() || y <= low || y >= high)) continue;
                var ring = new Vector3f[4];
                for (int k = 0; k < 4; k++)
                    ring[k] =
                            part.point(
                                    new Vector3f(
                                            x + (k == 1 || k == 2 ? hw : -hw),
                                            y,
                                            k < 2 ? -hd : hd));
                if (previous == null) face(ring[0], ring[1], ring[2], ring[3], color);
                else
                    for (int k = 0; k < 4; k++) {
                        int j = (k + 1) % 4;
                        face(previous[k], ring[k], ring[j], previous[j], color);
                    }
                if (i == 6) face(ring[3], ring[2], ring[1], ring[0], color);
                previous = ring;
            }
        }
    }

    /** A point of the weapon, given along it and across toward its edge and through its flat. */
    private static Vector3f on(
            Vector3f grip, Quaternionf turn, double along, double across, double through) {
        return turn.transform(new Vector3f((float) through, (float) across, (float) along).div(PX))
                .add(grip);
    }

    private void weapon(Camera c, Vector3f grip, Quaternionf turn, int steel) {
        int n = outline.length;
        double cx = 0, cy = 0;
        for (double[] p : outline) {
            cx += p[0] / n;
            cy += p[1] / n;
        }
        for (int side = -1; side <= 1; side += 2) {
            var middle = on(grip, turn, cx, cy, side * thick / 2);
            for (int i = 0; i < n; i++) {
                double[] a = outline[i], b = outline[(i + 1) % n];
                var p = on(grip, turn, a[0], a[1], side * thick / 2);
                var q = on(grip, turn, b[0], b[1], side * thick / 2);
                c.face(middle, p, q, q, steel);
            }
        }
        for (int i = 0; i < n; i++) {
            double[] a = outline[i], b = outline[(i + 1) % n];
            c.face(
                    on(grip, turn, a[0], a[1], -thick / 2),
                    on(grip, turn, b[0], b[1], -thick / 2),
                    on(grip, turn, b[0], b[1], thick / 2),
                    on(grip, turn, a[0], a[1], thick / 2),
                    0x7d8794);
        }
        double r = haft[2];
        double[][] ring = {{-r, -r}, {r, -r}, {r, r}, {-r, r}};
        for (int i = 0; i < 4; i++) {
            double[] a = ring[i], b = ring[(i + 1) % 4];
            c.face(
                    on(grip, turn, haft[0], a[0], a[1]),
                    on(grip, turn, haft[0], b[0], b[1]),
                    on(grip, turn, haft[1], b[0], b[1]),
                    on(grip, turn, haft[1], a[0], a[1]),
                    0x5a4634);
        }
    }

    private Vector3f travel(double t) {
        var p = support.art().root().at(t).place();
        return new Vector3f((float) p.x, (float) -p.y, (float) -p.z).div(PX);
    }

    private Vector3f socket(Graph.Side side, double t) {
        var track = plan.track(node, "main").at(t);
        var at = support.art().sockets().get(side).offset().at(t).place();
        return Drawing.place(track.turn().transform(new Vector3d(at)).add(track.place()), false);
    }

    /** The body with both fists on the shaft's sockets, as the game places them. */
    private Stance pose(double t) {
        Stance drawn = Drawing.body(clip, plan, node, t, false);
        var main =
                new Stance.Hand(
                        socket(Graph.Side.MAIN, t), drawn.main().elbow(), drawn.main().weapon());
        var other =
                support.art().sockets().containsKey(Graph.Side.OFF)
                        ? new Stance.Hand(
                                socket(Graph.Side.OFF, t),
                                drawn.other().elbow(),
                                drawn.other().weapon())
                        : drawn.other();
        return drawn.hands(main, other);
    }

    private Vector3f grip(double t) {
        return Drawing.place(plan.track(node, "main").at(t).place(), false);
    }

    private Quaternionf turn(double t) {
        return Drawing.weapon(plan.track(node, "main").at(t), false);
    }

    private Stance.Solved solve(Stance stance, double t, boolean air) {
        float scale = 1 / PX;
        var back = new Matrix4f().translation(0, 24, 0).scale(scale, -scale, -scale);
        var offset = travel(t);
        var feet = new Vec3(offset.x / scale, -offset.y / scale, -offset.z / scale);
        var stand = new Stand(feet, 0, 0);
        var shift = Drawing.place(support, clip, t, false);
        stance = stance.on(new Vector3f(stance.hips()).add(shift), stance.pelvis(), stance.head());
        if (air) {
            right.clear();
            left.clear();
            return stance.feet(
                            stance.mainFoot().moved(shift.x, shift.y, shift.z),
                            stance.otherFoot().moved(shift.x, shift.y, shift.z))
                    .solve(1, false, false);
        }
        stance =
                stance.feet(
                        right.place(
                                support,
                                "right",
                                t,
                                false,
                                stand,
                                feet,
                                back,
                                p -> true,
                                stance.mainFoot().moved(shift.x, shift.y, shift.z)),
                        left.place(
                                support,
                                "left",
                                t,
                                false,
                                stand,
                                feet,
                                back,
                                p -> true,
                                stance.otherFoot().moved(shift.x, shift.y, shift.z)));
        var solved = stance.solve(1, false, false, right.edge(), left.edge());
        right.solved(solved.mainLeg());
        left.solved(solved.otherLeg());
        return solved;
    }

    /** The lowest corner of the flat above the floor, in blocks. */
    private double gap(double t, double height) {
        double low = 1e9;
        var grip = grip(t);
        var turn = turn(t);
        for (double[] p : outline) low = Math.min(low, (24 - on(grip, turn, p[0], p[1], 0).y) * PX);
        return low + height;
    }

    private static double at(double[] rows, double t) {
        if (rows == null || rows.length == 0) return 0;
        double i = Math.clamp(t * 4, 0, rows.length - 1);
        int a = (int) Math.floor(i), b = Math.min(rows.length - 1, a + 1);
        return rows[a] + (rows[b] - rows[a]) * (i - a);
    }

    private void draw(
            BufferedImage sheet, int row, double t, JsonObject job, double[] air, Vector3f centre) {
        boolean flying = at(air, t) > 0.001;
        var stance = pose(t);
        var solved = solve(stance, t, flying);
        boolean live =
                plan.node(node).blows().stream()
                        .anyMatch(b -> t >= b.at().first() && t < b.at().end());
        int steel = live ? 0xffcd64 : 0xc9d2dc;
        var lift = new Vector3f(0, (float) (-at(air, t) / PX), 0);
        var offset = travel(t).sub(centre).add(lift);
        var base = sheet.createGraphics();
        for (int view = 0; view < 3; view++) {
            var g = (Graphics2D) base.create(W * view, H * row, W, H);
            g.setColor(new Color(view == 2 ? 0xe4e8ea : 0x192433));
            g.fillRect(1, 1, W - 2, H - 2);
            var c = new Camera(sheet, view, row, offset);
            // A floor of whole blocks, so travel and reach can be counted.
            var floor = new Camera(sheet, view, row, new Vector3f(centre).negate());
            g.setColor(new Color(view == 2 ? 0xb9c0c6 : 0x3a4a5e));
            for (int i = -4; i <= 4; i++) {
                var a = floor.project(new Vector3f(i / PX, 24 + 9 - 9, -4 / PX));
                var b = floor.project(new Vector3f(i / PX, 24, 4 / PX));
                g.drawLine((int) a.x, (int) a.y, (int) b.x, (int) b.y);
                a = floor.project(new Vector3f(-4 / PX, 24, i / PX));
                b = floor.project(new Vector3f(4 / PX, 24, i / PX));
                g.drawLine((int) a.x, (int) a.y, (int) b.x, (int) b.y);
            }
            if (job.has("target")) {
                var at = job.getAsJsonArray("target");
                var foot =
                        new Vector3f(at.get(0).getAsFloat(), 0, -at.get(1).getAsFloat())
                                .div(PX)
                                .add(0, 24, 0);
                floor.box(
                        new Limb(foot.sub(0, 1.95f / PX, 0), new Quaternionf(), Bend.NONE),
                        0,
                        .3f / PX,
                        .3f / PX,
                        0,
                        1.95f / PX,
                        0x6f7d5a);
            }
            c.box(new Limb(solved.neck(), solved.head(), Bend.NONE), 0, 4, 4, -8, 0, 0xe2eaf5);
            c.box(
                    new Limb(solved.neck(), solved.chest(), solved.waist()),
                    0,
                    4,
                    2,
                    0,
                    12,
                    0x98aaca);
            c.box(solved.main(), -1, 2, 2, -2, 10, 0xd66848);
            c.box(solved.other(), 1, 2, 2, -2, 10, 0x5996aa);
            c.box(solved.mainLeg(), 0, 2, 2, 0, 12, 0xbd594a);
            c.box(solved.otherLeg(), 0, 2, 2, 0, 12, 0x5085af);
            weapon(c, grip(t), turn(t), steel);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
            g.setColor(new Color(view == 2 ? 0x101723 : steel));
            String name = job.get("name").getAsString();
            g.drawString(
                    switch (view) {
                        case 0 -> name + "  /  SIDE  /  " + t + " t";
                        case 1 -> "REAR  /  " + t + " t";
                        default -> "SILHOUETTE  /  " + t + " t";
                    },
                    12,
                    22);
            g.dispose();
        }
        base.dispose();
    }

    public static void main(String[] args) throws IOException {
        Path dir = Path.of(args[0]);
        JsonObject spec =
                JsonParser.parseString(Files.readString(Path.of(args[1]))).getAsJsonObject();
        var root = ResourceLocation.parse("sketch:cut");
        var paths = new HashMap<ResourceLocation, BladePath>();
        var indexes = new HashMap<ResourceLocation, Plan.SupportIndex>();
        var supports = new HashMap<ResourceLocation, Support>();
        var clips = new HashMap<ResourceLocation, Clip>();
        var plans = new LinkedHashMap<ResourceLocation, Plan>();
        for (String file : new String[] {"cut", "heavy"}) {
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
                try {
                    SupportBake.validate(support, clip, path);
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException(name + ": " + e.getMessage());
                }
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
        for (var element : spec.getAsJsonArray("jobs")) {
            JsonObject job = element.getAsJsonObject();
            var plan =
                    plans.get(ResourceLocation.parse("sketch:" + job.get("graph").getAsString()));
            String node = job.get("node").getAsString();
            var key = plan.graph().nodes().get(node).clip();
            var slab = new Slab(clips.get(key), plan, supports.get(key), node, spec);
            flank = job.has("flank") ? job.get("flank").getAsFloat() : 1;
            double[] air =
                    job.has("air") ? new Gson().fromJson(job.get("air"), double[].class) : null;
            double[] ticks = new Gson().fromJson(job.get("ticks"), double[].class);
            double end = slab.clip.ticks();
            var centre =
                    slab.travel(job.has("centre") ? job.get("centre").getAsDouble() : end).mul(.5f);
            // Every quarter tick in order, so a planted foot keeps its mark. Pictures on the way.
            List<double[]> rows = new ArrayList<>();
            BufferedImage sheet =
                    ticks.length == 0
                            ? null
                            : new BufferedImage(
                                    W * 3, H * ticks.length, BufferedImage.TYPE_INT_RGB);
            for (int i = 0; i <= end * 4; i++) {
                double t = i / 4.0;
                boolean flying = at(air, t) > 0.001;
                var solved = slab.solve(slab.pose(t), t, flying);
                var grip = slab.grip(t);
                var turn = slab.turn(t);
                var move = slab.travel(t);
                var tip = on(grip, turn, slab.outline[4][0], 0, 0);
                var fist = slab.socket(Graph.Side.MAIN, t);
                var reached = Stance.hand(solved.main(), -1, new Quaternionf()).fist();
                var second = Stance.hand(solved.other(), 1, new Quaternionf()).fist();
                var other =
                        slab.support.art().sockets().containsKey(Graph.Side.OFF)
                                ? slab.socket(Graph.Side.OFF, t)
                                : second;
                var chest = solved.chest().transform(new Vector3f(0, 0, -1));
                rows.add(
                        new double[] {
                            t,
                            tip.x,
                            tip.y,
                            tip.z,
                            grip.x,
                            grip.y,
                            grip.z,
                            solved.hips().x,
                            solved.hips().y,
                            solved.hips().z,
                            solved.neck().x,
                            solved.neck().y,
                            solved.neck().z,
                            fist.x,
                            fist.y,
                            fist.z,
                            other.x,
                            other.y,
                            other.z,
                            slab.gap(t, at(air, t)),
                            reached.distance(fist),
                            second.distance(other),
                            solved.followed(),
                            chest.x,
                            chest.y,
                            chest.z,
                            move.x,
                            move.z
                        });
                for (int j = 0; j < ticks.length; j++) {
                    if (Math.abs(ticks[j] - t) < 1e-6) slab.draw(sheet, j, t, job, air, centre);
                }
            }
            if (sheet != null)
                ImageIO.write(
                        sheet, "png", new java.io.File(job.get("out").getAsString() + ".png"));
            Files.writeString(
                    Path.of(job.get("out").getAsString() + ".json"), new Gson().toJson(rows));
        }
    }
}
