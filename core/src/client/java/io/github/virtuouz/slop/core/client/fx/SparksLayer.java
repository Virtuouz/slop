package io.github.virtuouz.slop.core.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.impl.fx.SparksPlan;
import io.github.virtuouz.slop.core.impl.fx.SparksPlan.Spark;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Sparks stay where they were shed: the holder may move on. They pass through blocks. */
final class SparksLayer implements FxLayer {
    private static final ResourceLocation PICTURE =
            ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "textures/effect/spark.png");

    private final SparksPlan plan;
    private final Spark[] sparks;
    private Frame origin;

    SparksLayer(SparksPlan plan) {
        this.plan = plan;
        sparks = plan.launch();
    }

    @Override
    public void draw(FxDraw d) {
        if (origin == null) origin = d.at;
        float age = d.in.get("age");
        float alpha = d.alpha * plan.alpha().at(d.in);
        if (alpha <= 0) return;
        int hot = plan.color().colorAt(d.in), ember = plan.ember().colorAt(d.in);
        // Each spark is a square turned to the eye.
        Frame view =
                new Frame(
                        Vec3.ZERO, Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
        VertexConsumer out = d.light(PICTURE);
        for (int i = 0; i < sparks.length; i += 1 << d.level) {
            Spark s = sparks[i];
            float t = age - s.birth();
            if (t < 0 || t >= s.life()) continue;
            float travel = plan.travel(t);
            Vec3 at =
                    origin.point(s.along() + s.vx() * travel, s.vy() * travel, s.vz() * travel)
                            .subtract(0, plan.fall(t), 0);
            double turn = s.phase() + t * s.spin();
            float x = s.size() * (float) Math.cos(turn), y = s.size() * (float) Math.sin(turn);
            float fade = Math.min(1, (s.life() - t) / 10);
            float twinkle = .75F + .25F * (float) Math.sin(s.phase() + t * (.7 + s.spin()));
            Vec3 right = view.point(x, y, 0), up = view.point(-y, x, 0);
            Vec3 low = at.subtract(up), high = at.add(up);
            int color = fade < .6F ? ember : hot;
            float strength = alpha * fade * twinkle;
            d.light(out, low.subtract(right), color, strength, 0, 1);
            d.light(out, low.add(right), color, strength, 1, 1);
            d.light(out, high.add(right), color, strength, 1, 0);
            d.light(out, high.subtract(right), color, strength, 0, 0);
        }
    }
}
