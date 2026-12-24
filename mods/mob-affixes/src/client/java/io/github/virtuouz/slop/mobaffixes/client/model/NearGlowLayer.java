package io.github.virtuouz.slop.mobaffixes.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.mobaffixes.client.ClientSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Mob;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** The glow from the {@code _glowmask} texture. It draws the model again, so only near by. */
final class NearGlowLayer extends AutoGlowingGeoLayer<BossAnimations> {
    private final BossRenderer renderer;

    NearGlowLayer(BossRenderer renderer) {
        super(renderer);
        this.renderer = renderer;
    }

    @Override
    public void render(
            PoseStack pose,
            BossAnimations boss,
            BakedGeoModel model,
            RenderType type,
            MultiBufferSource buffers,
            VertexConsumer buffer,
            float partialTick,
            int light,
            int overlay) {
        Mob mob = renderer.getCurrentEntity();
        // Bigger mobs are seen from further.
        double range = ClientSettings.get().glowDistance() * Math.max(1, mob.getScale());
        double away =
                Minecraft.getInstance()
                        .gameRenderer
                        .getMainCamera()
                        .getPosition()
                        .distanceToSqr(mob.position());
        if (away <= range * range) {
            super.render(pose, boss, model, type, buffers, buffer, partialTick, light, overlay);
        }
    }
}
