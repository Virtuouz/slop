package io.github.virtuouz.slop.core.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.impl.fx.Noise;
import io.github.virtuouz.slop.core.impl.fx.RingPlan;
import io.github.virtuouz.slop.core.impl.fx.Trail;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Draws a {@code slop_core:ring}: a band round a middle, with a gap that can open. */
final class RingLayer implements FxLayer {
    private final RingPlan plan;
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
        VertexConsumer out = plan.light() ? d.light(texture) : d.cover(texture);
        Vec3 lastIn = null, lastOut = null;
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
            Vec3 a = frame.point(sin * inner, cos * inner, 0);
            Vec3 b = frame.point(sin * far, cos * far, 0);
            float u = (start + along) / 360 * plan.repeat() + turned;
            float soft =
                    plan.gapSoft() <= 0 || gap <= 0
                            ? 1
                            : Math.clamp(Math.min(along, span - along) / plan.gapSoft(), 0, 1);
            float here = alpha * soft;
            if (lastIn != null) {
                if (plan.light()) {
                    d.light(out, lastIn, color, lastA, lastU, 0);
                    d.light(out, lastOut, color, lastA, lastU, 1);
                    d.light(out, b, color, here, u, 1);
                    d.light(out, a, color, here, u, 0);
                    d.light(out, a, color, here, u, 0);
                    d.light(out, b, color, here, u, 1);
                    d.light(out, lastOut, color, lastA, lastU, 1);
                    d.light(out, lastIn, color, lastA, lastU, 0);
                } else {
                    d.cover(out, lastIn, color, lastA, lastU, 0);
                    d.cover(out, lastOut, color, lastA, lastU, 1);
                    d.cover(out, b, color, here, u, 1);
                    d.cover(out, a, color, here, u, 0);
                }
            }
            lastIn = a;
            lastOut = b;
            lastU = u;
            lastA = here;
        }
    }
}
