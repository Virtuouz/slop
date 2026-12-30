package io.github.virtuouz.slop.weapons.impl.arrow;

import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;

/** One bundle over one shaft over one feather. */
final class Fletching extends CustomRecipe {
    static final RecipeSerializer<Fletching> TYPE =
            new SimpleCraftingRecipeSerializer<>(Fletching::new);

    private Fletching(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= 1 && height >= 3;
    }

    private Optional<ArrowParts> parts(CraftingInput input, HolderLookup.Provider registries) {
        if (input.width() != 1 || input.height() != 3 || !input.getItem(2).is(Items.FEATHER))
            return Optional.empty();
        var bundle = Arrows.bundle(input.getItem(0)).filter(p -> p.effect(registries).isPresent());
        if (bundle.isEmpty()) return Optional.empty();
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(input.getItem(1).getItem());
        return registries
                .lookupOrThrow(WeaponRegistries.SHAFTS)
                .listElements()
                .filter(holder ->
                        holder.value().value().filter(s -> s.item().equals(item)).isPresent())
                .map(holder -> holder.key().location())
                .min(ResourceLocation::compareTo)
                .map(shaft ->
                        new ArrowParts(
                                bundle.get().head(), bundle.get().material(), Optional.of(shaft)));
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return parts(input, level.registryAccess()).isPresent();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return parts(input, registries)
                .map(parts -> {
                    ItemStack stack = new ItemStack(Arrows.ARROW, 8);
                    stack.set(Arrows.PARTS, parts);
                    return stack;
                })
                .orElse(ItemStack.EMPTY);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return TYPE;
    }
}
