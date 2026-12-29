package io.github.virtuouz.slop.metals.client.mixin;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.recipebook.RecipeButton;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RecipeButton.class)
abstract class RecipeButtonMixin {
    @Shadow
    public abstract RecipeHolder<?> getRecipe();

    @Inject(method = "getTooltipText", at = @At("RETURN"))
    private void slop_metals$heat(CallbackInfoReturnable<List<Component>> info) {
        if (getRecipe().value() instanceof AbstractCookingRecipe cooking) {
            int ticks = cooking.getCookingTime();
            String seconds =
                    ticks % 20 == 0 ? Integer.toString(ticks / 20) : Double.toString(ticks / 20.0);
            info.getReturnValue()
                    .add(
                            Component.translatable(
                                            "tooltip.slop_metals.cooking",
                                            cooking.getToastSymbol().getHoverName(),
                                            seconds)
                                    .withStyle(ChatFormatting.GOLD));
        }
    }
}
