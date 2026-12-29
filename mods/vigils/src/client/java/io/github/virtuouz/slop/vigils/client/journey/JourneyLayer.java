package io.github.virtuouz.slop.vigils.client.journey;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** What a journey lays over a player's body. */
final class JourneyLayer
        extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    JourneyLayer(PlayerRenderer renderer) {
        super(renderer);
    }

    @Override
    public void render(
            PoseStack stack,
            MultiBufferSource buffers,
            int light,
            AbstractClientPlayer player,
            float walkPosition,
            float walkSpeed,
            float partialTick,
            float age,
            float headYaw,
            float headPitch) {
        Showing now = ClientJourneys.of(player);
        if (now != null && !player.isInvisible()) {
            now.picture.over(now, player, getParentModel(), stack, buffers, light);
        }
    }
}
