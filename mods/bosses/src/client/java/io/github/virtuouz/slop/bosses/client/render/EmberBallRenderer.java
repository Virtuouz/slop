package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.morwenna.EmberBall;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** A flat picture of the ball that always faces the viewer. */
public class EmberBallRenderer extends EntityRenderer<EmberBall> {
    private static final ResourceLocation TEXTURE = SlopBosses.id("textures/effect/ember_ball.png");
    private static final float HALF = 0.4F;

    public EmberBallRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(
            EmberBall ball,
            float yaw,
            float partialTick,
            PoseStack poses,
            MultiBufferSource buffers,
            int light) {
        poses.pushPose();
        poses.translate(0, 0.25F, 0);
        poses.mulPose(entityRenderDispatcher.cameraOrientation());
        VertexConsumer quad = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        float[][] corners = {{-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, 0}, {-1, 1, 0, 0}};
        for (float[] corner : corners) {
            quad.addVertex(poses.last(), corner[0] * HALF, corner[1] * HALF, 0)
                    .setColor(-1)
                    .setUv(corner[2], corner[3])
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT)
                    .setNormal(poses.last(), 0, 1, 0);
        }
        poses.popPose();
        super.render(ball, yaw, partialTick, poses, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(EmberBall ball) {
        return TEXTURE;
    }
}
