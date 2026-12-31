package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.api.fx.Curve;
import io.github.virtuouz.slop.core.api.fx.FxKinds;
import io.github.virtuouz.slop.core.client.fx.Frame;
import io.github.virtuouz.slop.core.client.fx.FxDraw;
import io.github.virtuouz.slop.core.client.fx.FxLayer;
import io.github.virtuouz.slop.core.client.fx.FxLayers;
import java.util.Random;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Film lights. The hot centre and the spill are in the same additive picture. */
public final class BlastEffects implements ClientModInitializer {
    private interface Light extends FxKinds.Plan {
        @Override
        default boolean covers() {
            return false;
        }
    }

    private record Beam(float length, Curve radius, Curve alpha) implements Light {}

    private record Spray(
            float length,
            int count,
            int seed,
            float emit,
            float lifetime,
            float speed,
            float drag,
            float gravity,
            float size,
            Curve alpha)
            implements Light {}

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
                "slop_testbed:spray",
                p ->
                        new Spray(
                                p.number("length", 12, 0, 128),
                                p.whole("count", 3000, 1, 16384),
                                p.whole("seed", 71, 0, 65535),
                                p.number("emit", 50, 0, 400),
                                p.number("lifetime", 52, 1, 400),
                                p.number("speed", 0.38F, 0, 4),
                                p.number("drag", 0.14F, 0.001F, 1),
                                p.number("gravity", 0.009F, 0, 1),
                                p.number("size", 1, 0, 8),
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
        FxLayers.register(Spray.class, Cloud::new);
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

    private record Spark(
            float birth,
            float life,
            float along,
            float vx,
            float vy,
            float vz,
            float size,
            float phase,
            float spin) {
        static Spark make(Random random, Spray p) {
            double angle = random.nextDouble() * 2 * Math.PI;
            float speed = p.speed * (.35F + .8F * random.nextFloat());
            return new Spark(
                    p.emit * random.nextFloat(),
                    p.lifetime * (.6F + .55F * random.nextFloat()),
                    p.length * random.nextFloat(),
                    (random.nextFloat() - .5F) * p.speed * .55F,
                    speed * (float) Math.sin(angle),
                    speed * (float) Math.cos(angle),
                    p.size * (.18F + .52F * random.nextFloat()),
                    random.nextFloat() * 6.28F,
                    random.nextFloat() * .4F - .2F);
        }
    }

    private static final class Cloud implements FxLayer {
        private final Spray plan;
        private final Spark[] sparks;
        private Frame origin;

        Cloud(Spray plan) {
            this.plan = plan;
            Random random = new Random(plan.seed);
            sparks = new Spark[plan.count];
            for (int i = 0; i < sparks.length; i++) sparks[i] = Spark.make(random, plan);
        }

        @Override
        public void draw(FxDraw d) {
            if (origin == null) origin = d.at;
            float age = d.in.get("age");
            float alpha = d.alpha * plan.alpha.at(d.in);
            if (alpha <= 0) return;
            Frame view = camera(Vec3.ZERO);
            VertexConsumer out = d.light(picture("spark"));
            for (int i = 0; i < sparks.length; i += 1 << d.level) {
                Spark s = sparks[i];
                float t = age - s.birth;
                if (t < 0 || t >= s.life) continue;
                // Integrate drag analytically so skipped pictures never change the flight.
                float travel = (float) -Math.expm1(-plan.drag * t) / plan.drag;
                double fall = plan.gravity * (t - travel) / plan.drag;
                Vec3 at =
                        origin.point(s.along + s.vx * travel, s.vy * travel, s.vz * travel)
                                .subtract(0, fall, 0);
                double turn = s.phase + t * s.spin;
                float x = s.size * (float) Math.cos(turn), y = s.size * (float) Math.sin(turn);
                float fade = Math.min(1, (s.life - t) / 10);
                float twinkle = .75F + .25F * (float) Math.sin(s.phase + t * (.7 + s.spin));
                quad(
                        d,
                        out,
                        at,
                        view.point(x, y, 0),
                        view.point(-y, x, 0),
                        fade < .6F ? 0xffbc80 : 0xfff7ed,
                        alpha * fade * twinkle);
            }
        }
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
