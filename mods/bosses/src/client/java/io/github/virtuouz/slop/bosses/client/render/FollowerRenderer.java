package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.follower.Follower;
import io.github.virtuouz.slop.bosses.follower.FollowerKind;
import io.github.virtuouz.slop.bosses.follower.FollowerKinds;
import java.util.HashMap;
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

/** Draws one kind of follower, as a boss is drawn. */
final class FollowerRenderer extends EntityRenderer<Follower> {
    private static final ResourceLocation BAR = SlopBosses.id("textures/effect/nun_bar.png");
    private static final int BAR_PIXELS = 64;
    // In blocks. It is an eighth as high as it is wide.
    private static final float BAR_HALF = 0.8F;
    private static final float BAR_LIFT = 0.45F;

    private final Map<String, LookRenderer<Follower>> looks = new HashMap<>();
    private final boolean bar;

    FollowerRenderer(EntityRendererProvider.Context context, FollowerKind kind) {
        super(context);
        bar = kind.bar();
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
        if (bar && !follower.isDown() && !follower.isShielded() && Minecraft.renderNames()) {
            health(follower, pose, buffers);
        }
    }

    /** A small bar over its head, turned to the viewer. The game tells every player its health. */
    private void health(Follower follower, PoseStack pose, MultiBufferSource buffers) {
        float share = Mth.clamp(follower.getHealth() / follower.getMaxHealth(), 0, 1);
        pose.pushPose();
        pose.translate(0, follower.getBbHeight() + BAR_LIFT, 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(BAR));
        PoseStack.Pose at = pose.last();
        piece(buffer, at, 0, BAR_PIXELS, 0, 0);
        // Whole pixels, inside of a rim two wide.
        int room = BAR_PIXELS - 4;
        int left = Math.round(share * room);
        piece(buffer, at, 2, 2 + (share > 0 ? Math.max(1, left) : 0), 0.5F, 0.004F);
        pose.popPose();
    }

    /**
     * The columns of the bar from one to another, out of the upper or lower half of its picture.
     */
    private static void piece(
            VertexConsumer buffer, PoseStack.Pose pose, int from, int to, float v, float ahead) {
        float pixel = 2 * BAR_HALF / BAR_PIXELS;
        float left = from * pixel - BAR_HALF;
        float right = to * pixel - BAR_HALF;
        float half = 4 * pixel;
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
