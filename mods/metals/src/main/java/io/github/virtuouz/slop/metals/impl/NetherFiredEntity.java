package io.github.virtuouz.slop.metals.impl;

import io.github.virtuouz.slop.metals.SlopMetals;
import io.github.virtuouz.slop.metals.mixin.FurnaceEntityAccessor;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The game's own furnace in all but what it melts and burns. */
public final class NetherFiredEntity extends AbstractFurnaceBlockEntity {
    NetherFiredEntity(BlockPos pos, BlockState state) {
        super(NetherFiredFurnace.ENTITY, pos, state, NetherFiring.TYPE);
        var own = RecipeManager.createCheck(NetherFiring.TYPE);
        var cooler = RecipeManager.createCheck(RecipeType.BLASTING);
        RecipeManager.CachedCheck<SingleRecipeInput, AbstractCookingRecipe> both =
                (input, level) ->
                        any(own.getRecipeFor(input, level))
                                .or(() -> any(cooler.getRecipeFor(input, level)));
        ((FurnaceEntityAccessor) (Object) this).slop_metals$setQuickCheck(both);
    }

    /** Nobody puts another recipe into a holder, so a more general one is right as well. */
    @SuppressWarnings("unchecked")
    private static Optional<RecipeHolder<AbstractCookingRecipe>> any(
            Optional<? extends RecipeHolder<? extends AbstractCookingRecipe>> found) {
        return (Optional<RecipeHolder<AbstractCookingRecipe>>) found;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.slop_metals.nether_fired_furnace");
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new NetherFiredMenu(id, inventory, this, dataAccess);
    }

    @Override
    protected int getBurnDuration(ItemStack fuel) {
        // Ordinary fuel lasts half as long as in a furnace, as it does in the blast furnace.
        return fuel.is(NetherFiredFurnace.FUELS)
                ? SlopMetals.CONFIG.get().netherFuelSeconds() * 20
                : super.getBurnDuration(fuel) / 2;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == SLOT_FUEL && stack.is(NetherFiredFurnace.FUELS)
                || super.canPlaceItem(slot, stack);
    }
}
