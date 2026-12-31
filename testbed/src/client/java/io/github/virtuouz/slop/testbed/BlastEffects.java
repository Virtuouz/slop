package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.api.fx.Curve;
import io.github.virtuouz.slop.core.api.fx.FxKinds;
import io.github.virtuouz.slop.core.client.fx.Frame;
import io.github.virtuouz.slop.core.client.fx.FxDraw;
import io.github.virtuouz.slop.core.client.fx.FxLayers;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Film lights. The hot centre and the spill are in the same additive picture. The sparks are Core's
 * {@code slop_core:sparks}.
 */
public final class BlastEffects implements ClientModInitializer {
    private interface Light extends FxKinds.Plan {
        @Override
        default boolean covers() {
            return false;
        }
    }

    private record Beam(float length, Curve radius, Curve alpha) implements Light {}

    private record Flash(
            String shape,
            Curve angle,
            Curve x,
            Curve y,
            Curve width,
            Curve height,
            Curve color,
            Curve alpha)
            implements Light {}

    @Override
    public void onInitializeClient() {
        FxKinds.register(
                "slop_testbed:beam",
                p ->
                        new Beam(
                                p.number("length", 12, 0.1F, 128),
                                p.curve("radius", 1),
                                p.curve("alpha", 1)));
        FxKinds.register(
                "slop_testbed:flash",
                p ->
                        new Flash(
                                p.word("shape", "wash", "wash", "slash"),
                                p.curve("angle", 0),
                                p.curve("x", 0),
                                p.curve("y", 0),
                                p.curve("width", 3),
                                p.curve("height", 2),
                                p.color("color", 0xffffff),
                                p.curve("alpha", 1)));
        FxLayers.register(Beam.class, plan -> d -> beam(d, plan));
        FxLayers.register(Flash.class, plan -> d -> flash(d, plan));
    }

    private static ResourceLocation picture(String shape) {
        return ResourceLocation.fromNamespaceAndPath(
                "slop_testbed", "textures/blast/" + shape + ".png");
    }

    private static Frame camera(Vec3 at) {
        return new Frame(at, Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
    }

    private static void beam(FxDraw d, Beam plan) {
        float alpha = d.alpha * plan.alpha.at(d.in);
        float radius = plan.radius.at(d.in);
        if (alpha <= 0 || radius <= 0) return;
        Vec3 start = d.at.at();
        Vec3 axis = d.at.point(1, 0, 0).subtract(start);
        Vec3 normal = d.eye.subtract(start).normalize();
        Vec3 side = normal.cross(axis).normalize();
        VertexConsumer out = d.light(picture("beam"));
        // Allow the glow to extend beyond both ends of the bright rectangle.
        Vec3 center = start.add(axis.scale(plan.length / 2));
        Vec3 along = axis.scale(plan.length * .6);
        Vec3 across = side.scale(radius * 2.4);
        quad(d, out, center, along, across, 0xffffff, alpha);
        quad(d, out, center, along, across, 0xffedcf, alpha * .34F);
    }

    // The flash lives just beyond the near plane. Coordinates are in half-heights at 60 degrees.
    private static void flash(FxDraw d, Flash plan) {
        float alpha = d.alpha * plan.alpha.at(d.in);
        if (alpha <= 0) return;
        Frame view = camera(d.eye);
        float unit = .1F;
        Vec3 center = view.point(unit * plan.x.at(d.in), unit * plan.y.at(d.in), -.173205F);
        double angle = Math.toRadians(plan.angle.at(d.in));
        float x = unit * (float) Math.cos(angle), y = unit * (float) Math.sin(angle);
        Vec3 along = view.point(x, y, 0).subtract(d.eye).scale(plan.width.at(d.in));
        Vec3 across = view.point(-y, x, 0).subtract(d.eye).scale(plan.height.at(d.in));
        quad(
                d,
                d.light(picture(plan.shape)),
                center,
                along,
                across,
                plan.color.colorAt(d.in),
                alpha);
    }

    private static void quad(
            FxDraw d, VertexConsumer out, Vec3 center, Vec3 x, Vec3 y, int color, float alpha) {
        Vec3 low = center.subtract(y), high = center.add(y);
        d.light(out, low.subtract(x), color, alpha, 0, 1);
        d.light(out, low.add(x), color, alpha, 1, 1);
        d.light(out, high.add(x), color, alpha, 1, 0);
        d.light(out, high.subtract(x), color, alpha, 0, 0);
    }
}
