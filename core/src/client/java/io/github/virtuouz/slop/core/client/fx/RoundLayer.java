package io.github.virtuouz.slop.core.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.impl.fx.FloorClip.Point;
import io.github.virtuouz.slop.core.impl.fx.RoundPlan;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

final class RoundLayer implements FxLayer {
    private static final class White {
        static final ResourceLocation ID =
                ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "fx/solid");

        static {
            DynamicTexture texture = new DynamicTexture(1, 1, true);
            texture.getPixels().setPixelRGBA(0, 0, -1);
            texture.upload();
            Minecraft.getInstance().getTextureManager().register(ID, texture);
        }
    }

    private record Patch(Ground.Face face, Point a, Point b, Point c, Point e) {}

    private final List<Patch> disc = new ArrayList<>();
    private Vec3 center;
    private Ground.Face plane;
    private float extent;
    private int sectors;

    private final RoundPlan plan;
    private final Ground ground = new Ground();

    RoundLayer(RoundPlan plan) {
        this.plan = plan;
    }

    @Override
    public boolean projectsGround() {
        return true;
    }

    @Override
    public void draw(FxDraw d) {
        float radius = Math.clamp(plan.radius().at(d.in), 0, 8);
        float age = d.in.get("age");
        float alpha = Math.clamp(d.alpha, 0, 1) * plan.fill().at(d.in) * plan.fadeAt(radius, age);
        boolean wave = plan.speed() > 0;
        float outer = wave ? Math.min(age * plan.speed(), radius) : radius;
        if (outer <= 0 || alpha < .004F) return;
        float inner = wave ? Math.max(0, outer - Math.max(0, plan.width().at(d.in))) : 0;
        int pieces = Math.max(8, plan.pieces() >> d.level);
        ground.begin(d);
        var painter = painter(d, d.cover(White.ID), plan.color().colorAt(d.in), false, alpha);
        if (wave) {
            if (!d.at.at().equals(center) || radius != extent) {
                center = d.at.at();
                extent = radius;
                plane = ground.plane(radius);
            }
            circle(d, inner, outer, pieces, painter);
            return;
        }
        if (!d.at.at().equals(center) || extent != outer || pieces != sectors) {
            center = d.at.at();
            extent = outer;
            sectors = pieces;
            disc.clear();
            circle(
                    d,
                    0,
                    outer,
                    pieces,
                    (face, a, b, c, e) -> disc.add(new Patch(face, a, b, c, e)));
        }
        for (Patch patch : disc) painter.paint(patch.face, patch.a, patch.b, patch.c, patch.e);
    }

    private void circle(FxDraw d, float inner, float outer, int pieces, Ground.Painter painter) {
        Point lastIn = null, lastOut = null;
        for (int i = 0; i <= pieces; i++) {
            double angle = 2 * Math.PI * i / pieces;
            double x = Math.sin(angle), z = Math.cos(angle);
            Vec3 at = d.at.at();
            double noise =
                    plan.ragged() == 0
                            ? 0
                            : .5 + .5 * Math.sin((i % pieces) * 47.63 + d.number * 12.1);
            double fringe = plan.ragged() * noise;
            double leading = outer * (1 - .18 * fringe);
            double trailing = inner * (1 - .23 * fringe);
            float opacity = (float) (plan.rim() * Math.max(0, 1 - 1.7 * fringe));
            Point a =
                    new Point(
                            at.x + x * trailing,
                            at.z + z * trailing,
                            0,
                            0,
                            0,
                            plan.speed() > 0 ? 0 : 1);
            Point b = new Point(at.x + x * leading, at.z + z * leading, 0, 0, 0, opacity);
            if (i > 0 && (lastOut.alpha() > 0 || opacity > 0 || plan.speed() == 0)) {
                if (plane != null)
                    painter.paint(plane, inner == 0 ? a : lastIn, lastOut, b, inner == 0 ? b : a);
                else
                    ground.project(
                            inner == 0 ? List.of(a, lastOut, b) : List.of(lastIn, lastOut, b, a),
                            painter);
            }
            lastIn = a;
            lastOut = b;
        }
    }

    static Ground.Painter painter(
            FxDraw d, VertexConsumer out, int rgb, boolean light, float alpha) {
        return (face, a, b, c, e) -> {
            double y = face.y() + Ground.LIFT;
            vertex(d, out, rgb, light, alpha, y, a);
            vertex(d, out, rgb, light, alpha, y, b);
            vertex(d, out, rgb, light, alpha, y, c);
            vertex(d, out, rgb, light, alpha, y, e);
        };
    }

    private static void vertex(
            FxDraw d, VertexConsumer out, int rgb, boolean light, float alpha, double y, Point p) {
        Vec3 at = new Vec3(p.x(), y, p.z());
        if (light) d.light(out, at, rgb, alpha * p.alpha(), p.u(), p.v());
        else d.cover(out, at, rgb, alpha * p.alpha(), p.u(), p.v());
    }
}
