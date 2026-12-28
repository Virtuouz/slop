package io.github.virtuouz.slop.graves.client.sorrow;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.graves.client.SeenSorrows;
import io.github.virtuouz.slop.graves.client.SeenSorrows.Shown;
import io.github.virtuouz.slop.graves.impl.Clip;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.animal.horse.Horse;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Draws Sorrow in the place of its horse. Only for games with GeckoLib. */
public final class SorrowRenderer extends GeoReplacedEntityRenderer<Horse, SorrowAnimatable> {
    // Its lamp hangs in front of its face.
    private static final int LAMP = 10;
    private static final float SHADOW = 0.9F;
    // Its clips take it this far from where it stands, in blocks.
    private static final double AWAY = 5;
    // From where the game writes a name to over the rod of the lamp.
    private static final double NAME = 0.8;

    private SorrowRenderer(EntityRendererProvider.Context context) {
        super(context, new SorrowModel(), new SorrowAnimatable());
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        shadowRadius = SHADOW;
    }

    public static void register() {
        SeenSorrows.drawWith(SorrowRenderer::new);
    }

    @Override
    public void render(
            Horse horse,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        int lit =
                LightTexture.pack(
                        Math.max(LAMP, LightTexture.block(light)), LightTexture.sky(light));
        super.render(horse, yaw, partialTick, pose, buffers, lit);
    }

    @Override
    public boolean shouldRender(Horse horse, Frustum frustum, double x, double y, double z) {
        return horse.shouldRender(x, y, z)
                && frustum.isVisible(horse.getBoundingBox().inflate(AWAY));
    }

    /** None while it steps in or out, elsewhere than where its shadow would lie. */
    @Override
    protected float getShadowRadius(Horse horse) {
        Shown shown = SeenSorrows.get(horse);
        boolean here = shown != null && shown.clip() != Clip.ARRIVE && shown.clip() != Clip.LEAVE;
        return here ? SHADOW : 0;
    }

    @Override
    protected void renderNameTag(
            Horse horse,
            Component name,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            float partialTick) {
        Shown shown = SeenSorrows.get(horse);
        pose.pushPose();
        pose.translate(0, shown != null && shown.clip().kneels() ? 0 : NAME, 0);
        super.renderNameTag(horse, name, pose, buffers, light, partialTick);
        pose.popPose();
    }
}
