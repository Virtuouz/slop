package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.follower.Follower;
import io.github.virtuouz.slop.bosses.follower.FollowerKind;
import io.github.virtuouz.slop.bosses.follower.FollowerKinds;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws one kind of follower, as a boss is drawn. */
final class FollowerRenderer extends EntityRenderer<Follower> {
    private static final ResourceLocation BAR = SlopBosses.id("textures/effect/nun_bar.png");
    private static final int BAR_PIXELS = 32;
    private static final int BAR_ROWS = 5;
    // Of a follower's own width.
    private static final float BAR_SHARE = 0.85F;
    private static final float BAR_LIFT = 0.35F;
    // Whose bars may be in each other's way.
    private static final double BAR_NEAR = 12;

    private final Map<String, LookRenderer<Follower>> looks = new HashMap<>();

    FollowerRenderer(EntityRendererProvider.Context context, FollowerKind kind) {
        super(context);
        kind.looks()
                .forEach((name, look) ->
                        looks.put(
                                name,
                                LookRenderer.create(
                                        context,
                                        FollowerKinds.type(kind.name()),
                                        kind.name(),
                                        kind.width(),
                                        kind.height(),
                                        look)));
    }

    private LookRenderer<Follower> look(Follower follower) {
        return looks.getOrDefault(follower.look(), looks.get(""));
    }

    @Override
    public void render(
            Follower follower,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        // Sunk away with its boss.
        if (follower.isInvisible()) {
            return;
        }
        look(follower).render(follower, yaw, partialTick, pose, buffers, light);
        if (hasBar(follower) && Minecraft.renderNames()) {
            health(follower, partialTick, pose, buffers);
        }
    }

    private static boolean hasBar(Follower follower) {
        return follower.kind().bar()
                && !follower.isDown()
                && !follower.isShielded()
                && !follower.isInvisible();
    }

    private static double barWidth(Follower follower) {
        return follower.getBbWidth() * BAR_SHARE;
    }

    /** Where its bar is for the viewer, before others make it go higher. */
    private HealthBars.Bar place(Follower follower, float partialTick) {
        Vector3f at =
                follower.getPosition(partialTick)
                        .add(0, follower.getBbHeight() + BAR_LIFT, 0)
                        .subtract(entityRenderDispatcher.camera.getPosition())
                        .toVector3f();
        at.rotate(entityRenderDispatcher.cameraOrientation().conjugate(new Quaternionf()));
        double wide = barWidth(follower);
        // The camera looks along the negative z.
        return new HealthBars.Bar(at.x, at.y, -at.z, wide, wide * BAR_ROWS / BAR_PIXELS);
    }

    /** How much higher its bar has to be, in blocks, so that it covers no other's. */
    private double lift(Follower follower, float partialTick) {
        List<Follower> all =
                follower.level()
                        .getEntitiesOfClass(
                                Follower.class,
                                follower.getBoundingBox().inflate(BAR_NEAR),
                                FollowerRenderer::hasBar);
        if (all.size() < 2) {
            return 0;
        }
        // Always in the same order, so that no two change places.
        all.sort(Comparator.comparingInt(Entity::getId));
        List<HealthBars.Bar> bars = all.stream().map(each -> place(each, partialTick)).toList();
        return HealthBars.lifts(bars)[all.indexOf(follower)];
    }

    /** A small bar over its head, turned to the viewer. The game tells every player its health. */
    private void health(
            Follower follower, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        float share = Mth.clamp(follower.getHealth() / follower.getMaxHealth(), 0, 1);
        pose.pushPose();
        pose.translate(0, follower.getBbHeight() + BAR_LIFT, 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.translate(0, lift(follower, partialTick), 0);
        float pixel = (float) barWidth(follower) / BAR_PIXELS;
        pose.scale(pixel, pixel, pixel);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(BAR));
        PoseStack.Pose at = pose.last();
        piece(buffer, at, 0, BAR_PIXELS, 0, 0);
        // Whole pixels, inside of the rim.
        int room = BAR_PIXELS - 2;
        int left = Math.round(share * room);
        piece(buffer, at, 1, 1 + (share > 0 ? Math.max(1, left) : 0), 0.5F, 0.1F);
        pose.popPose();
    }

    /**
     * The columns of the bar from one to another, out of the upper or lower half of its picture, in
     * its pixels.
     */
    private static void piece(
            VertexConsumer buffer, PoseStack.Pose pose, int from, int to, float v, float ahead) {
        float left = from - BAR_PIXELS / 2F;
        float right = to - BAR_PIXELS / 2F;
        float half = BAR_ROWS / 2F;
        float u0 = (float) from / BAR_PIXELS;
        float u1 = (float) to / BAR_PIXELS;
        vertex(buffer, pose, left, -half, ahead, u0, v + 0.5F);
        vertex(buffer, pose, right, -half, ahead, u1, v + 0.5F);
        vertex(buffer, pose, right, half, ahead, u1, v);
        vertex(buffer, pose, left, half, ahead, u0, v);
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
    public ResourceLocation getTextureLocation(Follower follower) {
        return look(follower).getTextureLocation(follower);
    }
}
