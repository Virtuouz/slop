package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.bolt.Bolt;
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
 * The ring on the ground, a smaller one that closes on its middle as the time runs out, and then one
 * jagged bolt from high up. Its shape doesn't change while it is seen: nothing flickers. For players
 * who turned flashes off it is thinner and grows in.
 */
public final class BoltRenderer extends EntityRenderer<Bolt> {
    // Just over the ground.
    private static final float LIFT = 0.03F;
    private static final double HIGH = 48;
    private static final int PIECES = 16;
    private static final double WIDE = 0.8;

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
        // The strike comes with the tick the server counts, so no part of a tick is added to it.
        float age = bolt.tickCount + partialTick;
        float radius = bolt.width() / 2;
        float warn = bolt.warnTicks();
        if (age < warn) {
            flat(pose, buffers, texture(bolt, "ring"), radius, LIFT);
            flat(pose, buffers, texture(bolt, "close"), radius * (1 - 0.85F * age / warn), 2 * LIFT);
            return;
        }
        float since = age - warn;
        float left = 1 - Mth.clamp((since - 4) / (Bolt.SHOWN_TICKS - 4), 0, 1);
        if (left <= 0) {
            return;
        }
        boolean soft = Minecraft.getInstance().options.hideLightningFlash().get();
        double wide = WIDE * left * (soft ? 0.5 * Mth.clamp((since + 1) / 4, 0, 1) : 1);
        flat(pose, buffers, texture(bolt, "ring"), radius * (1 + 0.3F * (1 - left)) * left, LIFT);
        Vec3 eye =
                entityRenderDispatcher
                        .camera
                        .getPosition()
                        .subtract(bolt.getPosition(partialTick));
        VertexConsumer buffer =
                buffers.getBuffer(RenderType.entityCutoutNoCull(texture(bolt, "bolt")));
        PoseStack.Pose at = pose.last();
        // Each bolt has its own way down.
        RandomSource random = RandomSource.create(bolt.getId() * 7919L);
        Vec3 lean = new Vec3(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5).scale(8);
        Vec3 from = Vec3.ZERO;
        for (int i = 1; i <= PIECES; i++) {
            double up = (double) i / PIECES;
            Vec3 to = lean.scale(up).add(jag(random, 1.1)).add(0, HIGH * up, 0);
            piece(buffer, at, eye, from, to, wide, wide);
            // A branch here and there, thinner, down and away.
            if (i % 5 == 3) {
                Vec3 knee = to.add(jag(random, 2.5)).add(0, -1.8, 0);
                Vec3 end = knee.add(jag(random, 1.5)).add(0, -2.2, 0);
                piece(buffer, at, eye, to, knee, wide * 0.5, wide * 0.35);
                piece(buffer, at, eye, knee, end, wide * 0.35, 0);
            }
            from = to;
        }
    }

    private static Vec3 jag(RandomSource random, double reach) {
        return new Vec3(
                (random.nextDouble() * 2 - 1) * reach, 0, (random.nextDouble() * 2 - 1) * reach);
    }

    /** A straight piece of the bolt, turned to face who looks. */
    private static void piece(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            Vec3 eye,
            Vec3 from,
            Vec3 to,
            double fromWide,
            double toWide) {
        Vec3 side = to.subtract(from).cross(eye.subtract(from)).normalize();
        vertex(buffer, pose, from.subtract(side.scale(fromWide / 2)), 0, 1);
        vertex(buffer, pose, from.add(side.scale(fromWide / 2)), 1, 1);
        vertex(buffer, pose, to.add(side.scale(toWide / 2)), 1, 0);
        vertex(buffer, pose, to.subtract(side.scale(toWide / 2)), 0, 0);
    }

    private static void flat(
            PoseStack pose,
            MultiBufferSource buffers,
            ResourceLocation texture,
            float radius,
            float y) {
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        PoseStack.Pose at = pose.last();
        vertex(buffer, at, new Vec3(-radius, y, -radius), 0, 0);
        vertex(buffer, at, new Vec3(-radius, y, radius), 0, 1);
        vertex(buffer, at, new Vec3(radius, y, radius), 1, 1);
        vertex(buffer, at, new Vec3(radius, y, -radius), 1, 0);
    }

    private static void vertex(
            VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, float u, float v) {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
    }

    private static ResourceLocation texture(Bolt bolt, String part) {
        return SlopBosses.id("textures/effect/" + bolt.look() + "_" + part + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(Bolt bolt) {
        return texture(bolt, "bolt");
    }
}
