package io.github.virtuouz.slop.core.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.impl.fx.FloorClip.Point;
import io.github.virtuouz.slop.core.impl.fx.Lens;
import io.github.virtuouz.slop.core.impl.fx.Noise;
import io.github.virtuouz.slop.core.impl.fx.RingPlan;
import io.github.virtuouz.slop.core.impl.fx.Trail;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Draws a {@code slop_core:ring}: a band round a middle, with a gap that can open. */
final class RingLayer implements FxLayer {
    private final RingPlan plan;
    private Ground ground;
    private final ResourceLocation texture;
    private final Trail<Frame> trail = Frame.trail();

    RingLayer(RingPlan plan) {
        this.plan = plan;
        texture =
                ResourceLocation.parse(plan.texture())
                        .withPath(path -> "textures/" + path + ".png");
    }

    @Override
    public void tick(FxDraw d) {
        if (plan.lag() > 0) {
            trail.tick(d.at, Math.round(d.time));
        }
    }

    @Override
    public boolean projectsGround() {
        return true;
    }

    @Override
    public void draw(FxDraw d) {
        float alpha = plan.alpha().at(d.in) * d.alpha;
        float gap = Math.clamp(plan.gapWidth().at(d.in), 0, 360);
        float span = 360 - gap;
        if (alpha < 0.004F || span < 0.5F) {
            return;
        }
        float inner = plan.inner().at(d.in), outer = plan.outer().at(d.in);
        float start = plan.gapAt().at(d.in) + gap / 2;
        int color = plan.color().colorAt(d.in);
        float turned = plan.spin().at(d.in) * d.time / 360;
        int pieces = Math.max(4, Math.round((plan.pieces() >> d.level) * span / 360));
        // The whole ring follows late; where it hangs it is held, only its turning swings.
        Frame late = trail.late(d.at, d.partialTick, plan.lag(), plan.sway());
        Frame frame = new Frame(d.at.at(), late.turn()).facing(d.eye, plan.face());
        float pitch = plan.pitch().at(d.in);
        if (!d.ground && pitch != 0)
            frame =
                    new Frame(
                            frame.at(),
                            new org.joml.Quaternionf(frame.turn())
                                    .rotateX((float) Math.toRadians(pitch)));
        VertexConsumer out = plan.light() ? d.light(texture) : d.cover(texture);
        if (d.ground) {
            if (ground == null) ground = new Ground();
            ground.begin(d);
        }
        Ground.Painter painter =
                d.ground ? RoundLayer.painter(d, out, color, plan.light(), 1) : null;
        double yaw = 0;
        if (d.ground) {
            Vec3 left = frame.point(1, 0, 0).subtract(frame.at());
            yaw = Math.atan2(-left.z, left.x);
        }
        Lens lens =
                !d.ground && plan.depth() > 0
                        ? frame.lens(d.eye, plan.depth(), inner == 0 ? outer : inner)
                        : null;
        int bands = lens != null && inner == 0 ? 6 >> d.level : 1;
        Vec3[] last = new Vec3[bands + 1];
        float lastU = 0, lastA = 0;
        for (int i = 0; i <= pieces; i++) {
            float along = span * i / pieces;
            double angle = Math.toRadians(start + along);
            float sin = (float) Math.sin(angle), cos = (float) Math.cos(angle);
            float far = outer;
            if (plan.wobble() != 0) {
                // Round the ring without a seam: the chance is asked on a circle.
                far +=
                        plan.wobble()
                                * (2
                                                * Noise.at(
                                                        sin * 1.9F + 7,
                                                        cos * 1.9F + 3,
                                                        d.time / plan.wobbleTicks())
                                        - 1);
            }
            float u = (start + along) / 360 * plan.repeat() + turned;
            float soft =
                    plan.gapSoft() <= 0 || gap <= 0
                            ? 1
                            : Math.clamp(Math.min(along, span - along) / plan.gapSoft(), 0, 1);
            float here = alpha * soft;
            Vec3 a = null, lastIn = null;
            for (int j = 0; j <= bands; j++) {
                float v = j / (float) bands, prev = (j - 1) / (float) bands;
                float radius = j == 0 ? inner : far;
                Vec3 b;
                if (d.ground) {
                    b =
                            frame.at()
                                    .add(
                                            Math.sin(angle + yaw) * radius,
                                            0,
                                            Math.cos(angle + yaw) * radius);
                } else if (lens == null) b = frame.point(sin * radius, cos * radius, 0);
                else if (inner == 0) b = frame.point(lens.surface(sin * far, cos * far, far, v));
                else b = frame.point(lens.rim(sin * radius, cos * radius, inner, 0));
                Vec3 lastOut = last[j];
                if (j > 0 && i > 0) {
                    if (d.ground) {
                        ground.project(
                                List.of(
                                        new Point(lastIn.x, lastIn.z, 0, lastU, prev, lastA),
                                        new Point(lastOut.x, lastOut.z, 0, lastU, v, lastA),
                                        new Point(b.x, b.z, 0, u, v, here),
                                        new Point(a.x, a.z, 0, u, prev, here)),
                                painter);
                    } else if (plan.light()) {
                        d.light(out, lastIn, color, lastA, lastU, prev);
                        d.light(out, lastOut, color, lastA, lastU, v);
                        d.light(out, b, color, here, u, v);
                        d.light(out, a, color, here, u, prev);
                        d.light(out, a, color, here, u, prev);
                        d.light(out, b, color, here, u, v);
                        d.light(out, lastOut, color, lastA, lastU, v);
                        d.light(out, lastIn, color, lastA, lastU, prev);
                    } else {
                        d.cover(out, lastIn, color, lastA, lastU, prev);
                        d.cover(out, lastOut, color, lastA, lastU, v);
                        d.cover(out, b, color, here, u, v);
                        d.cover(out, a, color, here, u, prev);
                    }
                }
                lastIn = lastOut;
                last[j] = a = b;
            }
            lastU = u;
            lastA = here;
        }
    }
}
