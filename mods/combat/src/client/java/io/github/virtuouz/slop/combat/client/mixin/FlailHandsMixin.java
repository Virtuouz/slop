package io.github.virtuouz.slop.combat.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.effect.FlailHands;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Leave the entry available to hand observers before replacing vanilla drawing.
@Mixin(ItemInHandRenderer.class)
abstract class FlailHandsMixin {
    @Inject(
            method = "renderItem",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/client/renderer/ItemInHandRenderer;itemRenderer:Lnet/minecraft/client/renderer/entity/ItemRenderer;"),
            cancellable = true)
    private void slop_combat$drawFlail(
            LivingEntity holder,
            ItemStack stack,
            ItemDisplayContext context,
            boolean left,
            PoseStack poses,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        if (FlailHands.draw(holder, stack, context, left, poses, buffers, light)) info.cancel();
    }
}
