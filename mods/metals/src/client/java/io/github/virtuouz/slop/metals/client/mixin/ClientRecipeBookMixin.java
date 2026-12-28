package io.github.virtuouz.slop.metals.client.mixin;

import io.github.virtuouz.slop.metals.impl.NetherFiring;
import net.minecraft.client.ClientRecipeBook;
import net.minecraft.client.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game would put them there as well, but complain about each. */
@Mixin(ClientRecipeBook.class)
abstract class ClientRecipeBookMixin {
    @Inject(method = "getCategory", at = @At("HEAD"), cancellable = true)
    private static void slop_metals$ours(
            RecipeHolder<?> recipe, CallbackInfoReturnable<RecipeBookCategories> info) {
        if (recipe.value().getType() == NetherFiring.TYPE) {
            info.setReturnValue(RecipeBookCategories.UNKNOWN);
        }
    }
}
