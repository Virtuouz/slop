package io.github.virtuouz.slop.mobaffixes.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Creeper;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** The blue shell of a charged creeper, so that every creeper model shows it. */
final class ChargedLayer extends GeoRenderLayer<BossAnimations> {
    // The game's own picture, used where it is, not copied.
    private static final ResourceLocation SWIRL =
            ResourceLocation.withDefaultNamespace("textures/entity/creeper/creeper_armor.png");
    private static final float LARGER = 1.08F;

    private final BossRenderer renderer;

    ChargedLayer(BossRenderer renderer) {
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
        if (renderer.getCurrentEntity() instanceof Creeper creeper && creeper.isPowered()) {
            float moved = (creeper.tickCount + partialTick) * 0.01F % 1;
            RenderType swirl = RenderType.energySwirl(SWIRL, moved, moved);
            pose.pushPose();
            pose.scale(LARGER, LARGER, LARGER);
            renderer.reRender(
                    model,
                    pose,
                    buffers,
                    boss,
                    swirl,
                    buffers.getBuffer(swirl),
                    partialTick,
                    light,
                    overlay,
                    0xFF808080);
            pose.popPose();
        }
    }
}
