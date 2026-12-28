package io.github.virtuouz.slop.metals.impl;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;

public final class NetherFiredMenu extends AbstractFurnaceMenu {
    public static final MenuType<NetherFiredMenu> TYPE =
            new MenuType<>(NetherFiredMenu::new, FeatureFlags.VANILLA_SET);

    private NetherFiredMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(SLOT_COUNT), new SimpleContainerData(DATA_COUNT));
    }

    NetherFiredMenu(int id, Inventory inventory, Container furnace, ContainerData data) {
        // The game knows no other kinds of recipe books. It only decides whose is open or shut.
        super(TYPE, NetherFiring.TYPE, RecipeBookType.BLAST_FURNACE, id, inventory, furnace, data);
    }

    @Override
    protected boolean canSmelt(ItemStack stack) {
        return super.canSmelt(stack)
                || level.getRecipeManager()
                        .getRecipeFor(RecipeType.BLASTING, new SingleRecipeInput(stack), level)
                        .isPresent();
    }

    @Override
    protected boolean isFuel(ItemStack stack) {
        return stack.is(NetherFiredFurnace.FUELS) || super.isFuel(stack);
    }
}
