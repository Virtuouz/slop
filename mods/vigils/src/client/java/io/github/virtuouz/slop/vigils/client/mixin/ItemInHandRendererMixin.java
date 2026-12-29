package io.github.virtuouz.slop.vigils.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.vigils.client.journey.ClientJourneys;
import io.github.virtuouz.slop.vigils.client.journey.Showing;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
    @Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void slop_vigils$ownArms(
            float partialTick,
            PoseStack stack,
            MultiBufferSource.BufferSource buffers,
            LocalPlayer player,
            int light,
            CallbackInfo info) {
        Showing now = ClientJourneys.of(player);
        if (now != null && now.arms(player, stack, buffers, light)) {
            buffers.endBatch();
            info.cancel();
        }
    }
}
