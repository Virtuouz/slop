package io.github.virtuouz.slop.testbed.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.testbed.DartView;
import io.github.virtuouz.slop.testbed.Props;
import io.github.virtuouz.slop.testbed.Trace;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class TraceItemMixin {
    @Inject(method = "renderItem", at = @At("HEAD"), cancellable = true)
    private void slop_testbed$item(
            LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext context,
            boolean left,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        if (DartView.is(stack)) {
            info.cancel();
            return;
        }
        Trace.item(entity, stack, context, left, poseStack);
        if (Props.held(entity, stack, context, left, poseStack, buffers, light)) info.cancel();
    }
}
