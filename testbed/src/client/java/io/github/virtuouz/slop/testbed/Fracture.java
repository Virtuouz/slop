package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.api.fx.FxKinds;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import io.github.virtuouz.slop.core.api.fx.FxParams;
import io.github.virtuouz.slop.core.client.fx.FxDraw;
import io.github.virtuouz.slop.core.client.fx.FxLayer;
import io.github.virtuouz.slop.core.impl.fx.Noise;
import java.util.Random;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** The shell and each cut can be reconstructed at any instant, including across a camera cut. */
record Fracture(float first, float duration, Vec3 offset, float radius, int count)
        implements FxKinds.Plan, FxLayer {
    private static final ResourceLocation DUST =
            ResourceLocation.parse("slop_core:textures/effect/dust.png");

    static Fracture read(FxParams p) throws FxMistake {
        float[] xyz = p.numbers("offset", 0, 0, 0);
        return new Fracture(
                p.number("first", 0),
                p.number("duration", 14, 1, 300),
                new Vec3(xyz[0], xyz[1], xyz[2]),
                p.number("radius", 1.5F, 0.01F, 32),
                p.whole("cuts", 10, 1, 80));
    }

    @Override
    public boolean covers() {
        return true;
    }

    @Override
    public void draw(FxDraw d) {
        float t = (d.time * 1.5F - first) / duration;
        if (t <= 0 || t >= 1) return;
        Vec3 center = d.at.at().add(offset);
        float alpha = Math.min(1, Math.min(t * 5, (1 - t) * 4));
        VertexConsumer out = d.cover(DUST);
        Vec3[] row = new Vec3[33];
        for (int j = 0; j <= 16; j++) {
            double pitch = Math.PI * (j / 16.0 - 0.5);
            Vec3 previous = null, above = null;
            for (int i = 0; i <= 32; i++) {
                double yaw = i * Math.PI / 16;
                Vec3 unit =
                        new Vec3(
                                Math.sin(yaw) * Math.cos(pitch),
                                Math.sin(pitch),
                                Math.cos(yaw) * Math.cos(pitch));
                float noise =
                        Noise.at(
                                (float) unit.x * 3 + first,
                                (float) unit.y * 3 - t * 2,
                                (float) unit.z * 3);
                Vec3 point =
                        center.add(unit.scale(radius * (0.76 + 0.32 * noise) * Math.min(1, t * 5)));
                if (i > 0 && j > 0) {
                    int color = noise < 0.28 ? 0x090124 : noise < 0.58 ? 0x140194 : 0x310bfd;
                    float opacity = alpha * (0.42F + noise * 0.46F);
                    for (Vec3 corner : new Vec3[] {above, row[i], point, previous}) {
                        d.cover(out, corner, color, opacity, 0.5F, 0.5F);
                    }
                }
                above = row[i];
                previous = row[i] = point;
            }
        }
        VertexConsumer rays = d.light(DUST);
        Random random = new Random(Float.floatToIntBits(first));
        for (int i = 0; i < count; i++) {
            float age = (t - 0.12F - i * 0.46F / count) * 2;
            Vec3 axis = direction(random);
            Vec3 knot = center.add(direction(random).scale(radius * 0.68));
            if (age <= 0 || age >= 1) continue;
            Vec3 side =
                    axis.cross(d.eye.subtract(knot)).normalize().scale(radius * 0.022 * (1 - age));
            Vec3 reach = axis.scale(radius * (0.95 + age));
            Vec3 a = knot.subtract(reach.scale(1 - age * age));
            Vec3 b = knot.add(reach.scale(Math.min(1, age * 6)));
            Vec3 mid = a.lerp(b, 0.5);
            for (int sign : new int[] {-1, 1}) {
                Vec3 edge = side.scale(sign);
                d.light(rays, a, 0xb095ff, alpha * 0.35F, 0.5F, 0.5F);
                d.light(rays, mid.add(edge), 0xffffff, alpha, 0.5F, 0.5F);
                d.light(rays, b, 0x958aff, alpha * 0.46F, 0.5F, 0.5F);
                d.light(rays, mid.subtract(edge), 0xffffff, alpha, 0.5F, 0.5F);
            }
        }
    }

    private static Vec3 direction(Random r) {
        return new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
    }
}
