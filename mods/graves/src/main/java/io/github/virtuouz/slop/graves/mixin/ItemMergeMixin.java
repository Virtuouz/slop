package io.github.virtuouz.slop.graves.mixin;

import io.github.virtuouz.slop.graves.impl.LostItems;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
abstract class ItemMergeMixin {
    @Inject(
            method =
                    "merge(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("HEAD"),
            cancellable = true)
    private static void slopGraves$join(
            ItemEntity into,
            ItemStack first,
            ItemEntity from,
            ItemStack second,
            CallbackInfo info) {
        if (!LostItems.merge(into, from)) info.cancel();
    }
}
