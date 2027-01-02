package io.github.virtuouz.slop.core.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.impl.fx.FloorClip.Point;
import io.github.virtuouz.slop.core.impl.fx.MarkPlan;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

/** A dark split between banks of displaced floor. Bake the clipped faces on first sight. */
final class MarkLayer implements GroundMark {
    private final MarkPlan plan;
    private final Ground ground = new Ground();
    private final List<Patch> patches = new ArrayList<>();
    private Frame frame;
    private float size, length;
    private float retireAt = Float.POSITIVE_INFINITY;

    private record Patch(int until, int light, Corner a, Corner b, Corner c, Corner d) {}

    private record Corner(double x, double y, double z, float rise, int rgb, float u, float v) {
        void draw(
                FxDraw d,
                VertexConsumer out,
                int light,
                float alpha,
                float lift,
                float emission,
                int glowColor) {
            int color =
                    emission > 0
                            ? net.minecraft.util.FastColor.ARGB32.lerp(emission, rgb, glowColor)
                            : rgb;
            out.addVertex(
                            (float) (x - d.eye.x),
                            (float) (y - d.eye.y + rise * lift),
                            (float) (z - d.eye.z))
                    .setColor(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255 * alpha))
                    .setUv(u, v)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(0, 1, 0);
        }
    }

    MarkLayer(MarkPlan plan) {
        this.plan = plan;
    }

    public void retire(FxDraw d, boolean now) {
        retireAt = Math.min(retireAt, d.in.get("age") + (now ? 0 : 6));
    }

    public boolean active(FxDraw d) {
        return Math.min(retireAt, plan.duration().at(d.in)) > d.in.get("age");
    }

    @Override
    public boolean projectsGround() {
        return true;
    }

    @Override
    public void draw(FxDraw d) {
        float left = plan.duration().at(d.in) - d.in.get("age");
        if (left <= 0) return;
        float fade = plan.fade() == 0 ? 1 : Math.min(1, left / plan.fade());
        fade = Math.min(fade, (retireAt - d.in.get("age")) / 6);
        float alpha = Math.clamp(d.alpha, 0, 1) * fade;
        if (alpha < .004F) return;
        float width = Math.clamp(plan.size().at(d.in), 0, 1);
        float reach = Math.clamp(plan.length().at(d.in), 0, 8);
        if (width <= 0 || reach <= 0) return;
        if (!d.at.equals(frame) || size != width || length != reach) {
            frame = d.at;
            size = width;
            length = reach;
            bake(d);
        }
        VertexConsumer out =
                d.buffers.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        float lift = plan.lift() * alpha;
        float glow = Math.clamp(plan.glow().at(d.in) * d.added, 0, 1);
        int glowColor = plan.glowColor().colorAt(d.in);
        for (Patch patch : patches) {
            if (d.level > patch.until) continue;
            float emission = patch.a.rgb == 0x271e21 ? glow : 0;
            int light =
                    emission > 0
                            ? net.minecraft.client.renderer.LightTexture.FULL_BRIGHT
                            : patch.light;
            patch.a.draw(d, out, light, alpha, lift, emission, glowColor);
            patch.b.draw(d, out, light, alpha, lift, emission, glowColor);
            patch.c.draw(d, out, light, alpha, lift, emission, glowColor);
            patch.d.draw(d, out, light, alpha, lift, emission, glowColor);
            d.vertices += 4;
        }
    }

    private void bake(FxDraw d) {
        patches.clear();
        ground.begin(d);
        Vec3 left = frame.point(1, 0, 0).subtract(frame.at());
        double start = Math.atan2(-left.z, left.x) - Math.toRadians(plan.direction());
        for (int arm = 0; arm < plan.arms(); arm++) {
            double angle =
                    start
                            + Math.PI
                                    * 2
                                    * (arm + .25 * plan.scatter() * Math.sin(arm * 8.3))
                                    / plan.arms();
            double scale = length * (1 - plan.scatter() * .45 * (1 - Math.cos(arm * 4.1)));
            double x = scale * Math.sin(angle), z = scale * Math.cos(angle);
            for (var stroke : plan.strokes()) {
                List<Vec3> path = new ArrayList<>();
                for (var p : stroke.points()) {
                    path.add(
                            frame.at()
                                    .add(
                                            z * p.left() + x * p.forward(),
                                            0,
                                            -x * p.left() + z * p.forward()));
                }
                Section last = null;
                for (int i = 0; i < path.size(); i++) {
                    Vec3 at = path.get(i);
                    Vec3 before = at.subtract(path.get(Math.max(0, i - 1))).normalize();
                    Vec3 after =
                            path.get(Math.min(i + 1, path.size() - 1)).subtract(at).normalize();
                    // Both pieces meet on the same cross section, even at a sharp bend.
                    Vec3 tangent = before.add(after).normalize();
                    if (tangent.lengthSqr() == 0) tangent = after;
                    Vec3 normal = new Vec3(-tangent.z, 0, tangent.x);
                    float radius = stroke.points().get(i).width() * size * .5F;
                    Section next = new Section(at, normal, radius, i % 2 == 0 ? 8 : 6);
                    if (last != null && last.at.distanceToSqr(at) > 1e-8)
                        segment(d, stroke.until(), last, next);
                    last = next;
                }
            }
        }
    }

    private record Section(Vec3 at, Vec3 normal, float radius, int slope) {
        Point point(float side, boolean crest) {
            float width = side * radius;
            float rise = crest ? Math.min(1, radius * slope) : 0;
            return new Point(at.x + normal.x * width, at.z + normal.z * width, rise, 0, 0, 1);
        }
    }

    private void segment(FxDraw d, int until, Section a, Section b) {
        Point l = a.point(-1, false), m = a.point(1, false);
        Point k = b.point(-1, false), j = b.point(1, false);
        strip(d, until, 0x271e21, l, k, j, m);
        if (plan.lift() <= 0) return;
        // A long score consists of many small marks. Keep its banks through the
        // count-based detail change while the viewer is still close to the cut.
        int banks = Math.min(until, plan.bankUntil());
        for (int side = -1; side <= 1; side += 2) {
            Point p = a.point(side * 1.4F, true);
            Point q = b.point(side * 1.4F, true);
            strip(d, banks, 0x63514b, side < 0 ? l : m, side < 0 ? k : j, q, p);
            strip(
                    d,
                    banks,
                    side < 0 ? 0xfff8ed : 0xb0a59d,
                    p,
                    q,
                    b.point(side * 2.3F, false),
                    a.point(side * 2.3F, false));
        }
    }

    private void strip(FxDraw d, int until, int rgb, Point a, Point b, Point c, Point e) {
        ground.project(
                List.of(a, b, c, e),
                (face, w, x, y, z) -> {
                    if (face.water()) return;
                    var state = face.state();
                    if (d.surface != null
                            && !d.surface.isAir()
                            && face.bounds().contains(frame.at().x, frame.at().z))
                        state = d.surface;
                    var game = Minecraft.getInstance();
                    var model = game.getBlockRenderer().getBlockModel(state);
                    var sprite = model.getParticleIcon();
                    int color = rgb;
                    if (plan.bankUntil() > 0 && rgb != 0x271e21) {
                        var top =
                                model.getQuads(
                                        state,
                                        net.minecraft.core.Direction.UP,
                                        net.minecraft.util.RandomSource.create(
                                                face.pos().asLong()));
                        if (!top.isEmpty()) {
                            var quad = top.getFirst();
                            sprite = quad.getSprite();
                            if (quad.isTinted()) {
                                int tint =
                                        game.getBlockColors()
                                                .getColor(
                                                        state,
                                                        d.world,
                                                        face.pos(),
                                                        quad.getTintIndex());
                                color =
                                        net.minecraft.util.FastColor.ARGB32.multiply(
                                                rgb | 0xff000000, tint);
                            }
                        }
                    }
                    int light = LevelRenderer.getLightColor(d.world, face.pos().above());
                    patches.add(
                            new Patch(
                                    until,
                                    light,
                                    corner(face, w, sprite, color),
                                    corner(face, x, sprite, color),
                                    corner(face, y, sprite, color),
                                    corner(face, z, sprite, color)));
                });
    }

    private static Corner corner(Ground.Face face, Point p, TextureAtlasSprite sprite, int rgb) {
        float u = Math.clamp((float) (p.x() - face.pos().getX()) * .92F + .04F, .01F, .99F);
        float v = Math.clamp((float) (p.z() - face.pos().getZ()) * .92F + .04F, .01F, .99F);
        return new Corner(
                p.x(),
                face.y() + Ground.LIFT,
                p.z(),
                p.rise(),
                rgb,
                sprite.getU(u),
                sprite.getV(v));
    }
}
