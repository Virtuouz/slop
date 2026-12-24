package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The workbench's slots: the weapon, the material that pays, and the player's inventory. What lies
 * in the first two is the player's and goes back when the screen closes, however it closes.
 *
 * <p>There is no result slot, so nothing here is ever a second copy of an item: a swap changes the
 * weapon where it lies. More slots of the workbench's own go before the inventory's.
 */
public final class WorkbenchMenu extends AbstractContainerMenu {
    public static final int WEAPON = 0;
    public static final int MATERIAL = 1;
    public static final int OWN_SLOTS = 2;
    private static final int MAIN_SLOTS = 27;

    private final Container inputs = new SimpleContainer(OWN_SLOTS);
    private final ContainerLevelAccess access;
    private final HolderLookup.Provider registries;

    /** The player's side. */
    public WorkbenchMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL);
    }

    public WorkbenchMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(Workbench.MENU, id);
        this.access = access;
        this.registries = inventory.player.level().registryAccess();
        addSlot(
                new Slot(inputs, WEAPON, 15, 22) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return WeaponRegistries.typeOf(registries, stack.getItem()).isPresent();
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 1;
                    }
                });
        addSlot(
                new Slot(inputs, MATERIAL, 15, 46) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return isMaterial(stack);
                    }
                });
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, 132 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 190));
        }
    }

    public HolderLookup.Provider registries() {
        return registries;
    }

    private boolean isMaterial(ItemStack stack) {
        return registries.lookup(WeaponRegistries.MATERIALS).stream()
                .flatMap(lookup -> lookup.listElements())
                .flatMap(holder -> holder.value().value().stream())
                .anyMatch(material -> material.repairs(stack));
    }

    /**
     * Swaps in the part at this place of {@link Rework#parts}. The message comes from a player's
     * game, so everything is checked here; the screen shows the same reasons before it sends.
     */
    @Override
    public boolean clickMenuButton(Player player, int button) {
        List<ResourceLocation> parts = Rework.parts(registries);
        if (player.level().isClientSide() || button < 0 || button >= parts.size()) {
            return false;
        }
        ItemStack weapon = slots.get(WEAPON).getItem();
        ItemStack payment = slots.get(MATERIAL).getItem();
        if (weapon.isEmpty()
                || Rework.swap(registries, weapon, payment, parts.get(button)).isPresent()) {
            return false;
        }
        inputs.setChanged();
        access.execute((level, pos) ->
                level.playSound(
                        null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1, 0.8F));
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved;
        if (index < OWN_SLOTS) {
            moved = moveItemStackTo(stack, OWN_SLOTS, slots.size(), true);
        } else {
            // The workbench's slots take only what belongs there; else it changes rows.
            int hotbar = OWN_SLOTS + MAIN_SLOTS;
            moved =
                    moveItemStackTo(stack, 0, OWN_SLOTS, false)
                            || (index < hotbar
                                    ? moveItemStackTo(stack, hotbar, slots.size(), false)
                                    : moveItemStackTo(stack, OWN_SLOTS, hotbar, false));
        }
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        // A dead player's screen closes at once, so nothing is taken after death.
        return player.isAlive() && stillValid(access, player, Workbench.BLOCK);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide()) {
            clearContainer(player, inputs);
        }
    }
}
