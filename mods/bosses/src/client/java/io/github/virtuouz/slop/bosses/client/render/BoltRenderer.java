package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.bolt.Bolt;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * The ring on the ground, a smaller one that closes on its middle as the time runs out, and then
 * one jagged bolt from high up, with a burst of light, splinters and a mark of light where it
 * lands. The bolt keeps its shape and goes out from the top down: nothing flickers. For players who
 * turned flashes off it is thinner, grows in, and the burst is weak.
 */
public final class BoltRenderer extends EntityRenderer<Bolt> {
    // Just over the ground.
    private static final float LIFT = 0.03F;
    private static final int SIDES = 32;
    private static final double RIM = 0.2;
    private static final double HIGH = 48;
    // Across the whole bolt; the white core is an eighth of it.
    private static final double WIDE = 0.55;
    // In ticks after the strike: the bolt stands whole, then goes out from the top.
    private static final float STANDS = 3;
    private static final float GOES = 7;
    private static final float BURST = 6;
    private static final float SPLINTERS = 14;

    public BoltRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(Bolt bolt, Frustum frustum, double x, double y, double z) {
        // The bolt reaches far above the small box of the entity.
        return bolt.shouldRender(x, y, z);
    }

    @Override
    public void render(
            Bolt bolt,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        float age = bolt.tickCount + partialTick;
        float radius = bolt.width() / 2;
        float warn = bolt.warnTicks();
        Vec3 eye =
                entityRenderDispatcher.camera.getPosition().subtract(bolt.getPosition(partialTick));
        PoseStack.Pose at = pose.last();
        if (age < warn) {
            VertexConsumer ring = solid(buffers, bolt, "ring");
            flat(ring, at, radius, LIFT, 1);
            flat(solid(buffers, bolt, "close"), at, radius * (1 - 0.85F * age / warn), 2 * LIFT, 1);
            rim(solid(buffers, bolt, "rim"), at, radius);
            return;
        }
        float since = age - warn;
        if (since >= Bolt.SHOWN_TICKS) {
            return;
        }
        boolean soft = Minecraft.getInstance().options.hideLightningFlash().get();
        float fading = 1 - since / Bolt.SHOWN_TICKS;
        flat(glowing(buffers, bolt, "scorch"), at, radius * 1.8F, 2 * LIFT, fading);
        if (since < BURST) {
            float grown = since / BURST;
            float size = radius * (soft ? 0.6F : 1) * (0.8F + 1.2F * grown);
            float alpha = (soft ? 0.35F : 1) * (1 - grown * grown);
            VertexConsumer glow = glowing(buffers, bolt, "glow");
            facing(glow, at, eye, new Vec3(0, 0.4, 0), size, alpha, 0);
            flat(glow, at, size * 1.4F, 3 * LIFT, alpha);
        }
        RandomSource random = RandomSource.create(bolt.getId() * 7919L);
        if (since < STANDS + GOES) {
            // Everything above this has gone out.
            double top = HIGH * Math.min(1, 1 - (since - STANDS) / GOES) + 6;
            double wide = WIDE * (soft ? 0.6 * Mth.clamp((since + 1) / 4, 0, 1) : 1);
            bolt(glowing(buffers, bolt, "bolt"), at, eye, random, wide, top);
        }
        if (since < SPLINTERS) {
            splinters(glowing(buffers, bolt, "spark"), at, eye, bolt.getId(), since, radius);
        }
    }

    /** The way down and its branches, the same every frame for the same bolt. */
    private static void bolt(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            Vec3 eye,
            RandomSource random,
            double wide,
            double top) {
        Vec3 lean = new Vec3(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5).scale(9);
        List<Vec3> way = new ArrayList<>();
        way.add(Vec3.ZERO);
        double y = 0;
        while (y < HIGH) {
            // Long and short pieces, bent hard or hardly at all.
            y += 0.6 + random.nextDouble() * random.nextDouble() * 3.4;
            double reach = 0.15 + random.nextDouble() * 0.8;
            way.add(lean.scale(y / HIGH).add(jag(random, reach)).add(0, y, 0));
        }
        ribbon(buffer, pose, eye, way, wide, wide, top);
        for (int i = 2; i < way.size() - 2; i += 3 + random.nextInt(4)) {
            Vec3 out = jag(random, 1).normalize();
            List<Vec3> branch = new ArrayList<>();
            Vec3 tip = way.get(i);
            branch.add(tip);
            int pieces = 2 + random.nextInt(3);
            for (int piece = 0; piece < pieces; piece++) {
                tip =
                        tip.add(out.scale(0.4 + random.nextDouble() * 0.9))
                                .add(jag(random, 0.4))
                                .add(0, -0.3 - random.nextDouble() * 1.2, 0);
                branch.add(tip);
            }
            ribbon(buffer, pose, eye, branch, wide * 0.55, 0, top);
        }
    }

    private static Vec3 jag(RandomSource random, double reach) {
        return new Vec3(
                (random.nextDouble() * 2 - 1) * reach, 0, (random.nextDouble() * 2 - 1) * reach);
    }

    /**
     * A strip along the points that faces who looks. Neighbouring pieces share their ends, so that
     * no gap opens at a bend.
     */
    private static void ribbon(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            Vec3 eye,
            List<Vec3> way,
            double fromWide,
            double toWide,
            double top) {
        int last = way.size() - 1;
        Vec3[] left = new Vec3[last + 1];
        Vec3[] right = new Vec3[last + 1];
        float[] alpha = new float[last + 1];
        for (int i = 0; i <= last; i++) {
            Vec3 point = way.get(i);
            Vec3 along = way.get(Math.min(i + 1, last)).subtract(way.get(Math.max(i - 1, 0)));
            double wide = Mth.lerp((double) i / last, fromWide, toWide);
            Vec3 half = along.cross(eye.subtract(point)).normalize().scale(wide / 2);
            left[i] = point.subtract(half);
            right[i] = point.add(half);
            alpha[i] = (float) Mth.clamp((top - point.y) / 6, 0, 1);
        }
        for (int i = 0; i < last; i++) {
            if (alpha[i] <= 0 && alpha[i + 1] <= 0) {
                continue;
            }
            vertex(buffer, pose, left[i], 0, 1, alpha[i]);
            vertex(buffer, pose, right[i], 1, 1, alpha[i]);
            vertex(buffer, pose, right[i + 1], 1, 0, alpha[i + 1]);
            vertex(buffer, pose, left[i + 1], 0, 0, alpha[i + 1]);
        }
    }

    /** Small stars thrown out from where it landed, which fall as they fade. */
    private static void splinters(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            Vec3 eye,
            int seed,
            float since,
            float radius) {
        RandomSource random = RandomSource.create(seed * 131L + 5);
        for (int i = 0; i < 14; i++) {
            double turn = random.nextDouble() * Math.PI * 2;
            double out = radius * (0.08 + random.nextDouble() * 0.12);
            double up = 0.12 + random.nextDouble() * 0.28;
            double height = 0.2 + up * since - 0.018 * since * since;
            Vec3 middle =
                    new Vec3(
                            Math.cos(turn) * out * since,
                            Math.max(0.1, height),
                            Math.sin(turn) * out * since);
            float size = 0.12F + 0.16F * random.nextFloat();
            float spin = random.nextFloat() * Mth.PI + since * 0.15F;
            facing(buffer, pose, eye, middle, size, 1 - since / SPLINTERS, spin);
        }
    }

    /** A square around a point that faces who looks. */
    private static void facing(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            Vec3 eye,
            Vec3 middle,
            float size,
            float alpha,
            float spin) {
        Vec3 toward = eye.subtract(middle).normalize();
        Vec3 level = new Vec3(toward.z, 0, -toward.x).normalize();
        Vec3 upright = toward.cross(level).normalize();
        Vec3 right = level.scale(Mth.cos(spin)).add(upright.scale(Mth.sin(spin))).scale(size);
        Vec3 up = upright.scale(Mth.cos(spin)).subtract(level.scale(Mth.sin(spin))).scale(size);
        vertex(buffer, pose, middle.subtract(right).subtract(up), 0, 1, alpha);
        vertex(buffer, pose, middle.add(right).subtract(up), 1, 1, alpha);
        vertex(buffer, pose, middle.add(right).add(up), 1, 0, alpha);
        vertex(buffer, pose, middle.subtract(right).add(up), 0, 0, alpha);
    }

    private static void rim(VertexConsumer buffer, PoseStack.Pose pose, float radius) {
        for (int i = 0; i < SIDES; i++) {
            Vec3 from = around(radius, i);
            Vec3 to = around(radius, i + 1);
            vertex(buffer, pose, from, 0, 1, 1);
            vertex(buffer, pose, to, 1, 1, 1);
            vertex(buffer, pose, to.add(0, RIM, 0), 1, 0, 1);
            vertex(buffer, pose, from.add(0, RIM, 0), 0, 0, 1);
        }
    }

    private static Vec3 around(float radius, int side) {
        double angle = Math.PI * 2 * side / SIDES;
        // Just inside the dark edge of the ring.
        return new Vec3(Math.cos(angle) * radius * 0.92, LIFT, Math.sin(angle) * radius * 0.92);
    }

    private static void flat(
            VertexConsumer buffer, PoseStack.Pose pose, float radius, float y, float alpha) {
        vertex(buffer, pose, new Vec3(-radius, y, -radius), 0, 0, alpha);
        vertex(buffer, pose, new Vec3(-radius, y, radius), 0, 1, alpha);
        vertex(buffer, pose, new Vec3(radius, y, radius), 1, 1, alpha);
        vertex(buffer, pose, new Vec3(radius, y, -radius), 1, 0, alpha);
    }

    private static void vertex(
            VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, float u, float v, float alpha) {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z)
                .setColor(Mth.floor(alpha * 255) << 24 | 0xFFFFFF)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
    }

    private static VertexConsumer solid(MultiBufferSource buffers, Bolt bolt, String part) {
        return buffers.getBuffer(RenderType.entityCutoutNoCull(texture(bolt, part)));
    }

    private static VertexConsumer glowing(MultiBufferSource buffers, Bolt bolt, String part) {
        return buffers.getBuffer(RenderType.entityTranslucentEmissive(texture(bolt, part)));
    }

    private static ResourceLocation texture(Bolt bolt, String part) {
        return SlopBosses.id("textures/effect/" + bolt.look() + "_" + part + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(Bolt bolt) {
        return texture(bolt, "bolt");
    }
}
