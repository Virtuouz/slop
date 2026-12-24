package io.github.virtuouz.slop.mobaffixes.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.BoneShard;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.Snowball;

/**
 * Draws a skeleton's bone shard point first, turning as it flies, as two crossed pictures like an
 * arrow. Every other snowball is drawn as always.
 */
final class BoneShardRenderer extends ThrownItemRenderer<Snowball> {
    private static final ResourceLocation TEXTURE =
            SlopMobAffixes.id("textures/entity/bone_shard.png");
    // In blocks: the picture is 16 by 8.
    private static final float LENGTH = 0.7F;
    private static final float WIDTH = LENGTH / 2;
    private static final float SPIN = 40;

    BoneShardRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(
            Snowball entity,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        if (!BoneShard.is(entity.getItem())) {
            super.render(entity, yaw, partialTick, pose, buffers, light);
            return;
        }
        pose.pushPose();
        pose.mulPose(
                Axis.YP.rotationDegrees(
                        Mth.lerp(partialTick, entity.yRotO, entity.getYRot()) - 90));
        pose.mulPose(
                Axis.ZP.rotationDegrees(Mth.lerp(partialTick, entity.xRotO, entity.getXRot())));
        pose.mulPose(Axis.XP.rotationDegrees((entity.tickCount + partialTick) * SPIN));
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        for (int i = 0; i < 2; i++) {
            pose.mulPose(Axis.XP.rotationDegrees(90));
            PoseStack.Pose last = pose.last();
            corner(buffer, last, -LENGTH / 2, -WIDTH / 2, 0, 1, light);
            corner(buffer, last, LENGTH / 2, -WIDTH / 2, 1, 1, light);
            corner(buffer, last, LENGTH / 2, WIDTH / 2, 1, 0, light);
            corner(buffer, last, -LENGTH / 2, WIDTH / 2, 0, 0, light);
        }
        pose.popPose();
    }

    private static void corner(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            float x,
            float y,
            float u,
            float v,
            int light) {
        buffer.addVertex(pose, x, y, 0)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0, 1, 0);
    }
}
