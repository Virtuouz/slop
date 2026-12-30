package io.github.virtuouz.slop.combat.impl.clip;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** A flat-floor rehearsal from the packed joints and the server path. */
public final class Preview {
    private static final int W = 360;
    private static final int H = 272;
    private static final int INK = 0x101723;
    private static final int MAIN = 0xd66848;
    private static final int FREE = 0x5996aa;
    private static final int STEEL = 0xb1ecff;
    private static final int LIVE = 0xffcd64;

    private final Path dir;
    private final boolean mirror;
    private final Clip clip;
    private final Plan plan;
    private final Support support;
    private final Graph.Span live;

    private <T> T read(String kind, Codec<T> codec) throws IOException {
        var file = dir.resolve("data/sketch/slop_combat/" + kind + "/cut.json");
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file)))
                .getOrThrow();
    }

    private Preview(Path dir, boolean mirror) throws IOException {
        this.dir = dir;
        this.mirror = mirror;
        var id = ResourceLocation.parse("sketch:cut");
        var graph = read("graph", Graph.CODEC);
        var path = read("path", BladePath.CODEC);
        var profile = read("profile", Profile.CODEC);
        var paths = Plan.of(id, graph, k -> path).getOrThrow().paths();
        plan = new Plan(id, graph, paths, profile);
        support = read("support", Support.CODEC);
        var index = read("support", Plan.SupportIndex.CODEC);
        Plan.bind(
                        id,
                        read("manifest", Plan.Manifest.CODEC),
                        k -> DataResult.success(plan),
                        k -> DataResult.success(index))
                .getOrThrow();
        clip =
                Clip.read(
                        Files.readAllBytes(dir.resolve("assets/sketch/slop_combat/clip/cut.clip")));
        SupportBake.validate(support, clip, path);
        live = plan.node("cut").blows().getFirst().at();
    }

    private record Line(float depth, Runnable paint) {}

    private static void stroke(Graphics2D g, int color, float width, int x, int y, int a, int b) {
        g.setColor(new Color(color));
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(x, y, a, b);
    }

    private static final class Camera {
        private final Graphics2D g;
        private final int view;
        private final Vector3f offset;
        private final List<Line> lines = new ArrayList<>();

        Camera(Graphics2D g, int view, Vector3f offset) {
            this.g = g;
            this.view = view;
            this.offset = offset;
        }

        private Vector3f project(Vector3f point) {
            if (view == 2) {
                float zoom = 180 / Math.max(.14f, -point.z);
                return new Vector3f(W / 2f + zoom * point.x, H / 2f - zoom * point.y, point.z);
            }
            var p = new Vector3f(point).add(offset);
            if (view == 0) p.rotateY(1.57f);
            else p.rotateY(.35f);
            return new Vector3f(W / 2f - 5.15f * p.x, 232 + 5.15f * (p.y - 24) + .75f * p.z, p.z);
        }

        void bar(Vector3f a, Vector3f b, float width, int color) {
            var p = project(a);
            var q = project(b);
            lines.add(
                    new Line(
                            p.z + q.z,
                            () -> {
                                int x = Math.round(p.x), y = Math.round(p.y);
                                int u = Math.round(q.x), v = Math.round(q.y);
                                stroke(g, INK, width + 3, x, y, u, v);
                                stroke(g, color, width, x, y, u, v);
                                stroke(
                                        g,
                                        new Color(color).brighter().getRGB(),
                                        width * .22f,
                                        x,
                                        y - 2,
                                        u,
                                        v - 2);
                            }));
        }

        void sword(Vector3f fist, Vector3f tip, Vector3f edge, int color) {
            var centre = new Vector3f(fist).lerp(tip, .12f);
            float wide = view == 2 ? .1f : 2;
            bar(fist, tip, view == 2 ? 12 : 6, color);
            bar(
                    new Vector3f(centre).fma(wide, edge),
                    new Vector3f(centre).fma(-wide, edge),
                    view == 2 ? 7 : 4,
                    0xd4a461);
        }

        void limb(Limb limb, boolean leg, int color) {
            var bend = limb.point(new Vector3f(0, leg ? 6 : 4, 0));
            var end = limb.point(new Vector3f(0, leg ? 12 : 9, 0));
            bar(limb.at(), bend, leg ? 19 : 16, color);
            bar(bend, end, leg ? 16 : 13, color);
            if (leg) bar(end, limb.point(new Vector3f(0, 12, -2)), 12, 0xc7cfda);
        }

        void finish() {
            lines.sort(Comparator.comparingDouble(Line::depth));
            lines.forEach(line -> line.paint.run());
            g.dispose();
        }
    }

    private Vector3f travel(double t) {
        var p = support.art().root().at(t).place();
        return new Vector3f((float) (mirror ? -p.x : p.x), (float) -p.y, (float) -p.z)
                .mul((float) (1 / Support.PIXEL));
    }

    private Stance pose(double t) {
        return Drawing.body(clip, plan, "cut", t, mirror);
    }

    private static Vector3f tip(Stance stance) {
        return new Vector3f(stance.main().fist())
                .fma((float) (.9 / Support.PIXEL), stance.main().blade());
    }

    private void check() {
        for (double t = 0; t <= clip.ticks(); t += .125) {
            var stance = pose(t);
            var body = stance.solve(mirror ? -1 : 1, false, false);
            var point = stance.main().fist();
            var end = tip(stance);
            // Approximate the trunk by a capsule. Ignore the fist itself.
            for (int i = 2; i <= 16; i++) {
                var blade = new Vector3f(point).lerp(end, i / 16f);
                for (int j = 0; j <= 8; j++) {
                    var centre = new Vector3f(body.hips()).lerp(body.neck(), j / 8f);
                    if (blade.distance(centre) < 3) {
                        throw new IllegalArgumentException(
                                "blade passes through torso at tick " + t);
                    }
                }
            }
        }
    }

    private BufferedImage frame(double t, String name) {
        var image = new BufferedImage(W * 3, H, BufferedImage.TYPE_INT_RGB);
        var stance = pose(t);
        var solved = stance.solve(mirror ? -1 : 1, false, false);
        var offset = travel(t).sub(travel(clip.ticks()).mul(.5f));
        int color = t >= live.first() && t < live.end() ? LIVE : STEEL;
        var base = image.createGraphics();
        for (int view = 0; view < 3; view++) {
            var g = (Graphics2D) base.create(W * view, 0, W, H);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(0x192433));
            g.fillRect(1, 1, W - 2, H - 2);
            for (int y = 174; y < H; y += 16) stroke(g, 0x2a3b4e, 1, 0, y, W, y);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
            g.setColor(new Color(color));
            g.drawString(
                    switch (view) {
                        case 0 -> name + "  /  SIDE";
                        case 1 -> "REAR  /  " + (mirror ? "LEFT" : "RIGHT");
                        default -> "EYE  /  " + t + " t";
                    },
                    12,
                    22);
            var c = new Camera(g, view, offset);
            if (view == 2) {
                stroke(g, 0x779098, 1, W / 2 - 5, H / 2, W / 2 + 5, H / 2);
                stroke(g, 0x779098, 1, W / 2, H / 2 - 5, W / 2, H / 2 + 5);
                var hands = Drawing.own(clip, t, mirror);
                for (int i = 0; i < 2; i++) {
                    var h = hands[i];
                    c.bar(
                            new Vector3f(h.fist()).fma(-2f, h.forearm()),
                            h.fist(),
                            46,
                            i == 0 ? MAIN : FREE);
                }
                var hand = hands[0];
                c.sword(
                        hand.fist(),
                        new Vector3f(hand.fist()).fma(.75f, hand.blade()),
                        hand.weapon().transform(new Vector3f(0, 1, 0)),
                        color);
            } else {
                c.bar(solved.hips(), solved.neck(), 32, 0x667996);
                c.bar(solved.main().at(), solved.other().at(), 21, 0x879bb7);
                var head = solved.head().transform(new Vector3f(0, -4, 0)).add(solved.neck());
                c.bar(head, head, 39, 0xc8d4dd);
                c.bar(head, solved.head().transform(new Vector3f(0, 0, -4)).add(head), 6, 0xf6a955);
                c.limb(solved.main(), false, MAIN);
                c.limb(solved.other(), false, FREE);
                c.limb(solved.mainLeg(), true, 0xa14e44);
                c.limb(solved.otherLeg(), true, 0x41738d);
                c.sword(
                        stance.main().fist(),
                        tip(stance),
                        stance.main().weapon().transform(new Vector3f(0, 1, 0)),
                        color);
                for (int i = 1; i <= 8 && t >= i * .125; i++) {
                    double past = t - i * .125;
                    var dot = c.project(tip(pose(past)).add(travel(past)).sub(travel(t)));
                    g.setColor(new Color(0x70989b));
                    g.fillOval((int) dot.x, (int) dot.y, 4, 4);
                }
            }
            c.finish();
        }
        base.dispose();
        return image;
    }

    public static void main(String[] args) throws IOException {
        var preview = new Preview(Path.of(args[0]), Boolean.parseBoolean(args[1]));
        preview.check();
        var dir = preview.dir;
        var frames = Files.createDirectory(dir.resolve("frames"));
        var sheet = new BufferedImage(W * 3, H * 3, BufferedImage.TYPE_INT_RGB);
        var g = sheet.createGraphics();
        double[] times = {
            preview.live.first(),
            (preview.live.first() + preview.live.end()) / 2,
            preview.live.end()
        };
        for (int i = 0; i < 3; i++) g.drawImage(preview.frame(times[i], args[2]), 0, H * i, null);
        g.dispose();
        ImageIO.write(sheet, "png", dir.resolve("sheet.png").toFile());
        for (int i = 0; i <= preview.clip.ticks() * 4; i++) {
            ImageIO.write(
                    preview.frame(i * .25, args[2]), "png", frames.resolve(i + ".png").toFile());
        }
    }
}
