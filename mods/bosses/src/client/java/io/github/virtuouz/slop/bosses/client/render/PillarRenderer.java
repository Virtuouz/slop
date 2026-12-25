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
import net.minecraft.world.phys.Vec3;

/**
 * The circle on the ground, a small eclipse which the black covers as the time runs out, and then
 * the fire: a black heart with a blinding rim, its corona behind it, torn tips on top and long thin
 * streamers off its sides. It turns to face who looks, so that the rim is always where the black
 * ends. The flames drift upward and the outline changes every few ticks. It gives its own light.
 */
public final class PillarRenderer extends EntityRenderer<Pillar> {
    // Just over the ground, and the parts of the circle over each other.
    private static final float LIFT = 0.02F;
    // Blocks a tile of the textures is high.
    private static final float TILE = 4.5F;
    // How long they take to drift that far: the heart is slower than what is around it.
    private static final float HEART_TICKS = 34;
    private static final float CORONA_TICKS = 18;
    // The outline changes this often.
    private static final int SHAPE_TICKS = 3;
    // The last moment before it rises, when the ring shows its one bright stone.
    private static final int DIAMOND_TICKS = 6;
    // How wide the fire is at five heights: narrower at the foot, bulging above it.
    private static final float[] PROFILE = {0.82F, 1.1F, 1.0F, 0.92F, 0.6F};
    private static final int ROWS = 12;
    private static final int TIPS = 4;
    private static final int STREAMERS = 8;
    // Half the width of the heart and of the corona, as shares of the radius.
    private static final float HEART = 0.82F;
    private static final float CORONA = 1.3F;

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
        // A circle that only marks the ground has no body and no last moment.
        boolean burns = pillar.height() > 0.1F;
        flat(pose, buffers, texture(pillar, "ring"), radius * left, LIFT);
        flat(
                pose,
                buffers,
                texture(pillar, "fill"),
                radius * Mth.clamp(age / Math.max(1, warn), 0, 1) * left,
                2 * LIFT);
        // Over the black that covers it: the stone breaks out of the rim.
        if (burns && age < warn && age >= warn - DIAMOND_TICKS) {
            flat(pose, buffers, texture(pillar, "diamond"), radius * 1.25F, 3 * LIFT);
        }
        float up = Mth.clamp((age - warn) / rise, 0, 1);
        if (burns && age >= warn && left > 0) {
            Vec3 toCamera =
                    entityRenderDispatcher
                            .camera
                            .getPosition()
                            .subtract(pillar.getPosition(partialTick))
                            .multiply(1, 0, 1)
                            .normalize();
            fire(
                    pillar,
                    toCamera,
                    pose,
                    buffers,
                    age,
                    radius * (0.6F + 0.4F * left),
                    pillar.height() * up * left);
        }
        pose.popPose();
        super.render(pillar, yaw, partialTick, pose, buffers, light);
    }

    private static void fire(
            Pillar pillar,
            Vec3 near,
            PoseStack pose,
            MultiBufferSource buffers,
            float age,
            float radius,
            float height) {
        // Each pillar flickers in its own way.
        int seed = pillar.getId() * 31 + (int) age / SHAPE_TICKS;
        PoseStack.Pose at = pose.last();
        Vec3 right = new Vec3(near.z, 0, -near.x);
        float body = height * 0.88F;
        Vec3[] middles = new Vec3[ROWS + 1];
        float[] widths = new float[ROWS + 1];
        for (int row = 0; row <= ROWS; row++) {
            float up = (float) row / ROWS;
            float section = up * (PROFILE.length - 1);
            int below = Math.min((int) section, PROFILE.length - 2);
            float profile = Mth.lerp(section - below, PROFILE[below], PROFILE[below + 1]);
            widths[row] = radius * profile * (0.92F + 0.16F * random(seed, 1, row));
            float sway = row == 0 ? 0 : radius * 0.07F * (random(seed, 2, row) * 2 - 1);
            middles[row] = right.scale(sway).add(0, body * up, 0);
        }
        band(
                buffers.getBuffer(RenderType.entityCutoutNoCull(texture(pillar, "flame"))),
                at,
                middles,
                widths,
                CORONA,
                right,
                near.scale(-0.03),
                age / CORONA_TICKS);
        band(
                buffers.getBuffer(RenderType.entityCutoutNoCull(texture(pillar, "core"))),
                at,
                middles,
                widths,
                HEART,
                right,
                Vec3.ZERO,
                age / HEART_TICKS);
        float size = Math.min(1, height / 3);
        // The crown: torn tips at uneven heights.
        VertexConsumer tip =
                buffers.getBuffer(RenderType.entityCutoutNoCull(texture(pillar, "tip")));
        float wide = widths[ROWS] * HEART;
        for (int i = 0; i < TIPS; i++) {
            float side = (i + 0.5F) / TIPS * 2 - 1;
            Vec3 foot = middles[ROWS].add(right.scale(side * wide * 0.8F)).add(near.scale(0.02));
            Vec3 half = right.scale(wide * 0.45F);
            Vec3 up =
                    right.scale(radius * 0.35F * (random(seed, 30 + i, 1) - 0.5F))
                            .add(0, size * (0.4F + 1.2F * random(seed, 30 + i, 0)), 0);
            blade(tip, at, foot, half, up);
        }
        // Streamers that climb from the sides, out and up.
        VertexConsumer streamer =
                buffers.getBuffer(RenderType.entityCutoutNoCull(texture(pillar, "streamer")));
        for (int i = 0; i < STREAMERS; i++) {
            float climb = age / 16 + i / (float) STREAMERS;
            int round = pillar.getId() * 31 + (int) climb;
            float along = climb - (int) climb;
            int side = i % 2 == 0 ? 1 : -1;
            int row = 1 + (int) (random(round, i, 40) * (ROWS - 2));
            float length = size * (1.2F + 1.4F * random(round, i, 41)) * (1 - 0.6F * along);
            Vec3 way = right.scale(side * (0.35 + 0.4 * random(round, i, 42))).add(0, 1, 0);
            Vec3 foot =
                    middles[row]
                            .add(right.scale(side * widths[row] * (HEART - 0.05F + 0.25F * along)))
                            .add(0, along * 0.5F, 0)
                            .subtract(near.scale(0.02));
            Vec3 half = new Vec3(0, 1, 0).cross(near).scale(radius * 0.09F);
            blade(streamer, at, foot, half, way.normalize().scale(length));
        }
    }

    /** A strip from the ground up, across the eye's view, with its texture drifting upward. */
    private static void band(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            Vec3[] middles,
            float[] widths,
            float share,
            Vec3 right,
            Vec3 toward,
            float drift) {
        for (int row = 0; row < middles.length - 1; row++) {
            // The texture repeats: what is lower on it now was higher a moment ago.
            float low = drift - (float) middles[row].y / TILE;
            float high = drift - (float) middles[row + 1].y / TILE;
            Vec3 under = middles[row].add(toward);
            Vec3 over = middles[row + 1].add(toward);
            Vec3 atFoot = right.scale(widths[row] * share);
            Vec3 atTop = right.scale(widths[row + 1] * share);
            vertex(buffer, pose, under.subtract(atFoot), 0, low);
            vertex(buffer, pose, under.add(atFoot), 1, low);
            vertex(buffer, pose, over.add(atTop), 1, high);
            vertex(buffer, pose, over.subtract(atTop), 0, high);
        }
    }

    /** A flame that stands on a short line: its whole texture, from that line up and away. */
    private static void blade(
            VertexConsumer buffer, PoseStack.Pose pose, Vec3 middle, Vec3 half, Vec3 up) {
        vertex(buffer, pose, middle.subtract(half), 0, 1);
        vertex(buffer, pose, middle.add(half), 1, 1);
        vertex(buffer, pose, middle.add(half).add(up), 1, 0);
        vertex(buffer, pose, middle.subtract(half).add(up), 0, 0);
    }

    /** A pseudo-random share from 0 to 1, the same for the same three numbers. */
    private static float random(int a, int b, int c) {
        int mixed = a * 374761393 + b * 668265263 + c * 1103515245;
        mixed = (mixed ^ mixed >>> 13) * 1274126177;
        return ((mixed ^ mixed >>> 16) >>> 8 & 0xFFFF) / 65535F;
    }

    private static void vertex(
            VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, float u, float v) {
        vertex(buffer, pose, (float) at.x, (float) at.y, (float) at.z, u, v);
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
