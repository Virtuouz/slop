package io.github.virtuouz.slop.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.core.api.gear.tooltip.NameColor;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The name in a tooltip takes the color of its rarity. */
@Mixin(ItemStack.class)
public abstract class NameColorMixin {
    @ModifyExpressionValue(
            method = "getTooltipLines",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"))
    private Component slopCore$color(
            Component name, @Local(argsOnly = true) Item.TooltipContext context) {
        HolderLookup.Provider registries = context.registries();
        return registries == null
                ? name
                : NameColor.of(name, (ItemStack) (Object) this, registries);
    }
}
