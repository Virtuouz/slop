package io.github.virtuouz.slop.metals.client;

import io.github.virtuouz.slop.metals.impl.NetherFiredFurnace;
import io.github.virtuouz.slop.metals.impl.NetherFiring;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.ClientRecipeBook;
import net.minecraft.client.RecipeBookCategories;
import net.minecraft.client.gui.screens.recipebook.BlastingRecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

/** The blast furnace's recipes, and those that only a Nether-fired furnace has. */
public final class NetherFiredRecipeBook extends BlastingRecipeBookComponent {
    /**
     * @param shown what the blast furnace has under this tab
     */
    public List<RecipeCollection> withOurs(
            List<RecipeCollection> shown, RecipeBookCategories tab, ClientRecipeBook book) {
        if (tab == RecipeBookCategories.BLAST_FURNACE_BLOCKS) {
            return shown;
        }
        List<RecipeCollection> all = new ArrayList<>();
        for (RecipeCollection recipes : book.getCollection(RecipeBookCategories.UNKNOWN)) {
            if (recipes.getRecipes().getFirst().value().getType() == NetherFiring.TYPE) {
                all.add(recipes);
            }
        }
        all.addAll(shown);
        return all;
    }

    @Override
    protected Set<Item> getFuelItems() {
        Set<Item> fuels = new LinkedHashSet<>();
        for (Holder<Item> fuel : BuiltInRegistries.ITEM.getTagOrEmpty(NetherFiredFurnace.FUELS)) {
            fuels.add(fuel.value());
        }
        fuels.addAll(super.getFuelItems());
        return fuels;
    }
}
