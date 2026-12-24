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
 * The circle on the ground, which fills as the time runs out, and then the fire: three crossed and
 * bent sheets of flame, three curved ones around them, and tongues at their tops and sides. The
 * flames drift upward and the outline changes every few ticks. It gives its own light.
 */
public final class PillarRenderer extends EntityRenderer<Pillar> {
    // Just over the ground, and the parts of the circle over each other.
    private static final float LIFT = 0.02F;
    // Blocks a tile of the sheets' texture is high.
    private static final float TILE = 4.5F;
    // How long the flames take to drift that far: the heart is slower than what is around it.
    private static final float HEART_TICKS = 34;
    private static final float FLAME_TICKS = 18;
    // The outline changes this often.
    private static final int SHAPE_TICKS = 3;
    // How wide the fire is at five heights: narrower at the foot, bulging above it.
    private static final float[] PROFILE = {0.84F, 1.14F, 1.08F, 1.14F, 0.9F};
    private static final int ROWS = PROFILE.length - 1;
    private static final int SHEETS = 3;
    private static final int SIDE_TONGUES = 6;
    // Nothing reaches farther from the middle than this share of the radius.
    private static final float REACH = 1.12F;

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
        if (age >= warn && left > 0) {
            fire(
                    pillar,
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
            PoseStack pose,
            MultiBufferSource buffers,
            float age,
            float radius,
            float height) {
        // Each pillar flickers in its own way.
        int seed = pillar.getId() * 31 + (int) age / SHAPE_TICKS;
        PoseStack.Pose at = pose.last();
        VertexConsumer heart =
                buffers.getBuffer(RenderType.entityCutoutNoCull(texture(pillar, "core")));
        for (int sheet = 0; sheet < SHEETS; sheet++) {
            float angle = sheet * Mth.PI / SHEETS + age * 0.012F;
            Vec3[][] points = new Vec3[ROWS + 1][3];
            float top = height * (0.7F + 0.22F * random(seed, sheet, 9));
            for (int row = 0; row <= ROWS; row++) {
                float width = radius * PROFILE[row] * (0.9F + 0.2F * random(seed, sheet, row));
                float bend = radius * 0.35F * (random(seed, sheet + 10, row) * 2 - 1);
                float y = top * row / ROWS;
                for (int column = 0; column < 3; column++) {
                    float along = (column - 1) * width;
                    float across = column == 1 ? bend : 0;
                    points[row][column] =
                            point(
                                    seed,
                                    row,
                                    radius,
                                    along * Mth.cos(angle) - across * Mth.sin(angle),
                                    y,
                                    along * Mth.sin(angle) + across * Mth.cos(angle));
                }
            }
            sheet(heart, at, points, age / HEART_TICKS + sheet * 0.31F);
        }
        VertexConsumer flame =
                buffers.getBuffer(RenderType.entityCutoutNoCull(texture(pillar, "flame")));
        Vec3[][] tops = new Vec3[SHEETS][];
        for (int sheet = 0; sheet < SHEETS; sheet++) {
            float angle = (sheet + 0.5F) * Mth.TWO_PI / SHEETS - age * 0.018F;
            Vec3[][] points = new Vec3[ROWS + 1][2];
            float top = height * (0.55F + 0.4F * random(seed, sheet + 20, 9));
            for (int row = 0; row <= ROWS; row++) {
                float out = radius * PROFILE[row] * (0.88F + 0.24F * random(seed, sheet + 20, row));
                float y = top * row / ROWS;
                for (int column = 0; column < 2; column++) {
                    float a = angle + (column - 0.5F) * 1.8F;
                    points[row][column] =
                            point(seed, row, radius, out * Mth.cos(a), y, out * Mth.sin(a));
                }
            }
            sheet(flame, at, points, age / FLAME_TICKS + sheet * 0.37F);
            tops[sheet] = points[ROWS];
        }
        // Torn tips, at uneven heights, and tongues that lick off the sides.
        VertexConsumer tip =
                buffers.getBuffer(RenderType.entityCutoutNoCull(texture(pillar, "tip")));
        float size = Math.min(1, height / 3);
        for (int sheet = 0; sheet < SHEETS; sheet++) {
            tongue(
                    tip,
                    at,
                    tops[sheet][0],
                    tops[sheet][1],
                    size * (0.5F + 1.1F * random(seed, sheet + 30, 0)),
                    (random(seed, sheet + 30, 1) - 0.5F) * radius * 0.5F);
            float angle = sheet * Mth.PI / SHEETS + age * 0.012F;
            float out = radius * PROFILE[ROWS] * 0.8F;
            float high = height * (0.62F + 0.2F * random(seed, sheet, 9));
            tongue(
                    tip,
                    at,
                    new Vec3(-out * Mth.cos(angle), high, -out * Mth.sin(angle)),
                    new Vec3(out * Mth.cos(angle), high, out * Mth.sin(angle)),
                    size * (0.8F + 1.2F * random(seed, sheet + 33, 0)),
                    (random(seed, sheet + 33, 1) - 0.5F) * radius * 0.6F);
        }
        for (int i = 0; i < SIDE_TONGUES; i++) {
            // Each climbs from a place of its own, and then starts somewhere else.
            float climb = age / 14 + i / (float) SIDE_TONGUES;
            int round = pillar.getId() * 31 + (int) climb;
            float along = climb - (int) climb;
            float angle = random(round, i, 40) * Mth.TWO_PI;
            float y = height * (0.05F + 0.6F * random(round, i, 41) + 0.2F * along);
            float out = radius * (0.7F + 0.2F * along);
            float wide = radius * 0.28F * (1 - 0.6F * along);
            Vec3 middle = new Vec3(out * Mth.cos(angle), y, out * Mth.sin(angle));
            Vec3 half = new Vec3(-Mth.sin(angle), 0, Mth.cos(angle)).scale(wide);
            tongue(
                    tip,
                    at,
                    middle.subtract(half),
                    middle.add(half),
                    size * 1.1F * (1 - 0.5F * along),
                    radius * (REACH - 0.9F));
        }
    }

    /** A place on a sheet: all of them lean together, and none reaches too far. */
    private static Vec3 point(int seed, int row, float radius, float x, float y, float z) {
        if (row > 0) {
            x += radius * 0.16F * (random(seed, 50, row) * 2 - 1);
            z += radius * 0.16F * (random(seed, 51, row) * 2 - 1);
        }
        float far = Mth.sqrt(x * x + z * z);
        if (far > radius * REACH) {
            x *= radius * REACH / far;
            z *= radius * REACH / far;
        }
        return new Vec3(x, y, z);
    }

    /** A pseudo-random share from 0 to 1, the same for the same three numbers. */
    private static float random(int a, int b, int c) {
        int mixed = a * 374761393 + b * 668265263 + c * 1103515245;
        mixed = (mixed ^ mixed >>> 13) * 1274126177;
        return ((mixed ^ mixed >>> 16) >>> 8 & 0xFFFF) / 65535F;
    }

    private static void sheet(
            VertexConsumer buffer, PoseStack.Pose pose, Vec3[][] points, float drift) {
        int columns = points[0].length - 1;
        for (int row = 0; row < points.length - 1; row++) {
            // The texture repeats: what is lower on it now was higher a moment ago.
            float low = drift - (float) points[row][0].y / TILE;
            float high = drift - (float) points[row + 1][0].y / TILE;
            for (int column = 0; column < columns; column++) {
                float u = (float) column / columns;
                float next = (column + 1F) / columns;
                vertex(buffer, pose, points[row][column], u, low);
                vertex(buffer, pose, points[row][column + 1], next, low);
                vertex(buffer, pose, points[row + 1][column + 1], next, high);
                vertex(buffer, pose, points[row + 1][column], u, high);
            }
        }
    }

    /** One pointed flame that stands on a line, its point moved aside and out. */
    private static void tongue(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            Vec3 from,
            Vec3 to,
            float length,
            float lean) {
        // It starts inside what it stands on, so that a hole there can't part the two.
        Vec3 sunk = new Vec3(0, Math.min(0.6, length * 0.6), 0);
        from = from.subtract(sunk);
        to = to.subtract(sunk);
        length += (float) sunk.y;
        Vec3 middle = from.add(to).scale(0.5);
        Vec3 along = to.subtract(from).normalize();
        Vec3 out = new Vec3(middle.x, 0, middle.z).normalize().scale(Math.max(0, lean));
        Vec3 up = out.add(along.scale(Math.min(0, lean))).add(0, length, 0);
        vertex(buffer, pose, from, 0, 1);
        vertex(buffer, pose, to, 1, 1);
        vertex(buffer, pose, to.add(up), 1, 0);
        vertex(buffer, pose, from.add(up), 0, 0);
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
