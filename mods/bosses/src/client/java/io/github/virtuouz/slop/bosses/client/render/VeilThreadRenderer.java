package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.morwenna.VeilThread;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** A thin, sagging thread of light: two crossed strips from the nun to Morwenna. */
public class VeilThreadRenderer extends EntityRenderer<VeilThread> {
    private static final ResourceLocation TEXTURE =
            SlopBosses.id("textures/effect/veil_thread.png");
    private static final float HALF = 0.035F;
    private static final int PIECES = 16;
    private static final double SAG = 0.3;

    public VeilThreadRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(
            VeilThread thread,
            float yaw,
            float partialTick,
            PoseStack poses,
            MultiBufferSource buffers,
            int light) {
        Vec3 reach = thread.reach();
        Vec3 side = reach.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = side.cross(reach).normalize();
        VertexConsumer quads = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        // The light runs slowly toward her, so that players see whom it is for.
        float shift = -(thread.tickCount + partialTick) / 24;
        for (int i = 0; i < PIECES; i++) {
            Vec3 a = point(reach, i);
            Vec3 b = point(reach, i + 1);
            float u0 = shift + i * 0.5F;
            for (Vec3 across : new Vec3[] {side, up}) {
                Vec3 half = across.scale(HALF);
                vertex(quads, poses, a.subtract(half), u0, 1);
                vertex(quads, poses, b.subtract(half), u0 + 0.5F, 1);
                vertex(quads, poses, b.add(half), u0 + 0.5F, 0);
                vertex(quads, poses, a.add(half), u0, 0);
            }
        }
        super.render(thread, yaw, partialTick, poses, buffers, light);
    }

    private static Vec3 point(Vec3 reach, int piece) {
        double t = (double) piece / PIECES;
        return reach.scale(t).add(0, -4 * SAG * t * (1 - t), 0);
    }

    private static void vertex(VertexConsumer quads, PoseStack poses, Vec3 at, float u, float v) {
        quads.addVertex(poses.last(), (float) at.x, (float) at.y, (float) at.z)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(poses.last(), 0, 1, 0);
    }

    @Override
    public ResourceLocation getTextureLocation(VeilThread thread) {
        return TEXTURE;
    }
}
