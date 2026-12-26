package io.github.virtuouz.slop.bosses.client.called;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.called.CalledPortal;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * A plain portal: an upright black disk with a rim. What it has left is seen twice, in the rim,
 * which goes dark piece by piece, and in a bar over it.
 */
public final class PortalRenderer extends EntityRenderer<CalledPortal> {
    private static final int DARK = 0x08050a;
    private static final int SPENT = 0x4a4048;
    private static final int STRUCK = 0xffffff;
    private static final int PIECES = 32;
    private static final float BAR_HALF = 1.1F;
    private static final float BAR_HIGH = 0.2F;

    public PortalRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(
            CalledPortal portal,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        float share = portal.stageShare(partialTick);
        float size =
                switch (portal.stage()) {
                    case CalledPortal.COMES -> share * share * (3 - 2 * share);
                    case CalledPortal.GOES -> 1 - share * share;
                    default -> 1;
                };
        float left = Mth.clamp(portal.getHealth() / portal.getMaxHealth(), 0, 1);
        if (portal.isGoing()) {
            left = 0;
        }
        float half = portal.getBbHeight() / 2;
        pose.pushPose();
        pose.translate(0, half, 0);
        if (portal.isThere()) {
            bar(portal, left, half + 0.45F, pose, buffers);
        }
        pose.mulPose(Axis.YP.rotationDegrees(180 - portal.getYRot()));
        // It trembles when it is struck.
        float jolt = portal.hurtTime > 0 ? 0.06F * Mth.sin((portal.hurtTime - partialTick) * 3) : 0;
        pose.translate(jolt, 0, 0);
        pose.scale(size, size, 1);
        disk(portal, left, new Solid(buffers, pose.last()));
        pose.popPose();
        super.render(portal, yaw, partialTick, pose, buffers, light);
    }

    private static void disk(CalledPortal portal, float left, Solid solid) {
        float wide = portal.getBbWidth() / 2;
        float high = portal.getBbHeight() / 2;
        int rim = portal.hurtTime > 0 ? STRUCK : portal.rim();
        for (int i = 0; i < PIECES; i++) {
            float a = Mth.TWO_PI * i / PIECES;
            float b = Mth.TWO_PI * (i + 1) / PIECES;
            both(
                    solid,
                    new float[] {0, 0, 0},
                    new float[] {0, 0, 0},
                    around(wide, high, 0.86F, a),
                    around(wide, high, 0.86F, b),
                    Solid.color(DARK));
            both(
                    solid,
                    around(wide, high, 0.86F, b),
                    around(wide, high, 0.86F, a),
                    around(wide, high, 1, a),
                    around(wide, high, 1, b),
                    Solid.color(i < left * PIECES ? rim : SPENT));
        }
    }

    /** From the top around. */
    private static float[] around(float wide, float high, float out, float angle) {
        return new float[] {Mth.sin(angle) * wide * out, Mth.cos(angle) * high * out, 0};
    }

    private static void both(Solid solid, float[] a, float[] b, float[] c, float[] d, int color) {
        solid.face(a, b, c, d, color);
        solid.face(d, c, b, a, color);
    }

    private void bar(
            CalledPortal portal, float left, float up, PoseStack pose, MultiBufferSource buffers) {
        pose.pushPose();
        pose.translate(0, up, 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        Solid solid = new Solid(buffers, pose.last());
        float edge = 0.04F;
        strip(solid, -BAR_HALF, BAR_HALF, 0, BAR_HIGH, 0, DARK);
        strip(solid, -BAR_HALF + edge, BAR_HALF - edge, edge, BAR_HIGH - edge, 0.005F, SPENT);
        float end = Mth.lerp(left, -BAR_HALF + edge, BAR_HALF - edge);
        strip(solid, -BAR_HALF + edge, end, edge, BAR_HIGH - edge, 0.01F, portal.rim());
        pose.popPose();
    }

    private static void strip(
            Solid solid, float x0, float x1, float y0, float y1, float z, int color) {
        solid.face(
                new float[] {x0, y0, z},
                new float[] {x1, y0, z},
                new float[] {x1, y1, z},
                new float[] {x0, y1, z},
                Solid.color(color));
    }

    @Override
    public ResourceLocation getTextureLocation(CalledPortal portal) {
        return SlopBosses.id("textures/effect/bula_plain.png");
    }
}
