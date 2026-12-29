package io.github.virtuouz.slop.metals.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.metals.client.HammerInHand;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
    @WrapMethod(method = "renderHandsWithItems")
    private void slop_metals$hammer(
            float partial,
            PoseStack poseStack,
            MultiBufferSource.BufferSource buffers,
            LocalPlayer player,
            int light,
            Operation<Void> usual) {
        HammerInHand.draw(() -> usual.call(partial, poseStack, buffers, player, light));
    }

    @ModifyExpressionValue(
            method = "renderHandsWithItems",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/client/renderer/ItemInHandRenderer;mainHandItem:Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack slop_metals$hammerInOwnHand(
            ItemStack held, @Local(argsOnly = true) LocalPlayer player) {
        return HammerInHand.shown(player, held);
    }
}
