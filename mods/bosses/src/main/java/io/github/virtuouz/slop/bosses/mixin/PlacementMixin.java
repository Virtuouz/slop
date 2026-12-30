package io.github.virtuouz.slop.bosses.mixin;

import io.github.virtuouz.slop.bosses.entity.Barricade;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.ItemUsedOnLocationTrigger;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemUsedOnLocationTrigger.class)
abstract class PlacementMixin {
    @Inject(
            method =
                    "trigger(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("HEAD"))
    private void slop_bosses$placed(
            ServerPlayer player, BlockPos pos, ItemStack stack, CallbackInfo ci) {
        if ((Object) this == CriteriaTriggers.PLACED_BLOCK
                && stack.getItem() instanceof BlockItem item
                && player.level().getBlockState(pos).is(item.getBlock())) {
            Barricade.placed(player, pos.immutable());
        }
    }
}
