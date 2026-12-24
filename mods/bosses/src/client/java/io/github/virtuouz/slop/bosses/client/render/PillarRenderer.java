package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.pillar.Pillar;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The circle on the ground, which fills as the time runs out, and then the pillar: a core and a
 * ragged shell of eight sides each, whose flames drift upward. It gives its own light and changes
 * only smoothly.
 */
public final class PillarRenderer extends EntityRenderer<Pillar> {
    private static final int SIDES = 8;
    // Just over the ground, and the parts of the circle over each other.
    private static final float LIFT = 0.02F;
    // Blocks a tile of the flames' texture is high, and how long it takes to drift that far.
    private static final float TILE = 3;
    private static final float DRIFT_TICKS = 24;

    public PillarRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(
            Pillar pillar,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        float age = pillar.age() + partialTick;
        float radius = pillar.width() / 2;
        float warn = pillar.warnTicks();
        float rise = Math.max(1, pillar.riseTicks());
        float fadeFrom = warn + pillar.riseTicks() + pillar.burnTicks();
        float left = 1 - Mth.clamp((age - fadeFrom) / Math.max(1, pillar.fadeTicks()), 0, 1);
        pose.pushPose();
        flat(pose, buffers, texture(pillar, "ring"), radius * left, LIFT);
        flat(
                pose,
                buffers,
                texture(pillar, "fill"),
                radius * Mth.clamp(age / Math.max(1, warn), 0, 1) * left,
                2 * LIFT);
        float up = Mth.clamp((age - warn) / rise, 0, 1);
        // A circle that only marks the ground has no body.
        if (age >= warn && left > 0 && pillar.height() > 0.1F) {
            float height = pillar.height() * up * left;
            float drift = age / DRIFT_TICKS;
            float turn = age * 0.02F;
            float body = height * 0.8F;
            prism(
                    pose,
                    buffers,
                    texture(pillar, "core"),
                    radius * 0.6F * left,
                    0,
                    body,
                    drift,
                    turn);
            prism(
                    pose,
                    buffers,
                    texture(pillar, "flame"),
                    radius * left,
                    0,
                    body,
                    drift * 1.5F,
                    -turn);
            tips(pose, buffers, texture(pillar, "tip"), radius * left, body, height, -turn);
        }
        pose.popPose();
        super.render(pillar, yaw, partialTick, pose, buffers, light);
    }

    private static ResourceLocation texture(Pillar pillar, String part) {
        return SlopBosses.id("textures/effect/" + pillar.look() + "_" + part + ".png");
    }

    private static void flat(
            PoseStack pose,
            MultiBufferSource buffers,
            ResourceLocation texture,
            float radius,
            float y) {
        if (radius <= 0) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        PoseStack.Pose at = pose.last();
        vertex(buffer, at, -radius, y, -radius, 0, 0);
        vertex(buffer, at, -radius, y, radius, 0, 1);
        vertex(buffer, at, radius, y, radius, 1, 1);
        vertex(buffer, at, radius, y, -radius, 1, 0);
    }

    private static void prism(
            PoseStack pose,
            MultiBufferSource buffers,
            ResourceLocation texture,
            float radius,
            float from,
            float to,
            float drift,
            float turn) {
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        PoseStack.Pose at = pose.last();
        // The texture repeats: what is lower on it now was higher a moment ago.
        float low = drift + (to - from) / TILE;
        for (int side = 0; side < SIDES; side++) {
            float a = turn + side * Mth.TWO_PI / SIDES;
            float b = turn + (side + 1) * Mth.TWO_PI / SIDES;
            float u = side % 4 / 4F;
            vertex(buffer, at, radius * Mth.cos(a), from, radius * Mth.sin(a), u, low);
            vertex(buffer, at, radius * Mth.cos(b), from, radius * Mth.sin(b), u + 0.25F, low);
            vertex(buffer, at, radius * Mth.cos(b), to, radius * Mth.sin(b), u + 0.25F, drift);
            vertex(buffer, at, radius * Mth.cos(a), to, radius * Mth.sin(a), u, drift);
        }
    }

    private static void tips(
            PoseStack pose,
            MultiBufferSource buffers,
            ResourceLocation texture,
            float radius,
            float from,
            float to,
            float turn) {
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        PoseStack.Pose at = pose.last();
        for (int side = 0; side < SIDES; side++) {
            float a = turn + side * Mth.TWO_PI / SIDES;
            float b = turn + (side + 1) * Mth.TWO_PI / SIDES;
            // Every other one is shorter.
            float high = side % 2 == 0 ? to : from + (to - from) * 0.6F;
            vertex(buffer, at, radius * Mth.cos(a), from, radius * Mth.sin(a), 0, 1);
            vertex(buffer, at, radius * Mth.cos(b), from, radius * Mth.sin(b), 1, 1);
            vertex(buffer, at, radius * Mth.cos(b), high, radius * Mth.sin(b), 1, 0);
            vertex(buffer, at, radius * Mth.cos(a), high, radius * Mth.sin(a), 0, 0);
        }
    }

    private static void vertex(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            float x,
            float y,
            float z,
            float u,
            float v) {
        buffer.addVertex(pose, x, y, z)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
    }

    @Override
    public ResourceLocation getTextureLocation(Pillar pillar) {
        return texture(pillar, "flame");
    }
}
