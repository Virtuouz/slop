package io.github.virtuouz.slop.metals.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.metals.client.NetherFiredRecipeBook;
import java.util.List;
import net.minecraft.client.ClientRecipeBook;
import net.minecraft.client.RecipeBookCategories;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RecipeBookComponent.class)
abstract class RecipeBookComponentMixin {
    @WrapOperation(
            method = "updateCollections",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/ClientRecipeBook;getCollection(Lnet/minecraft/client/RecipeBookCategories;)Ljava/util/List;"))
    private List<RecipeCollection> slop_metals$ours(
            ClientRecipeBook book,
            RecipeBookCategories tab,
            Operation<List<RecipeCollection>> original) {
        List<RecipeCollection> shown = original.call(book, tab);
        return (Object) this instanceof NetherFiredRecipeBook ours
                ? ours.withOurs(shown, tab, book)
                : shown;
    }
}
