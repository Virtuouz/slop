package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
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
 * The workbench's slots: the weapon, the material that pays, a gem, and the player's inventory.
 * What lies in the first three is the player's and goes back when the screen closes, however it
 * closes.
 *
 * <p>There is no result slot, so nothing here is ever a second copy of an item: a swap or a gem
 * changes the weapon where it lies. More slots of the workbench's own go before the inventory's.
 */
public final class WorkbenchMenu extends AbstractContainerMenu {
    public static final int WEAPON = 0;
    public static final int MATERIAL = 1;
    public static final int GEM = 2;
    public static final int OWN_SLOTS = 3;

    /** Button numbers from here on set the gem into the slot that many further. */
    public static final int GEM_BUTTONS = 10_000;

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
                new Slot(inputs, WEAPON, 15, 20) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return WeaponRegistries.typeOf(registries, stack.getItem()).isPresent()
                                || Weapons.isRolled(stack);
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 1;
                    }
                });
        addSlot(
                new Slot(inputs, MATERIAL, 15, 40) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return isMaterial(stack);
                    }
                });
        addSlot(
                new Slot(inputs, GEM, 15, 60) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return Gear.gemOf(stack).isPresent();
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
     * Swaps in the part at this place of {@link Rework#parts}, or sets the gem. The message comes
     * from a player's game, so everything is checked here; the screen shows the same reasons before
     * it sends.
     */
    @Override
    public boolean clickMenuButton(Player player, int button) {
        List<ResourceLocation> parts = Rework.parts(registries);
        boolean gem = button >= GEM_BUTTONS;
        if (player.level().isClientSide() || button < 0 || !gem && button >= parts.size()) {
            return false;
        }
        ItemStack weapon = slots.get(WEAPON).getItem();
        if (weapon.isEmpty()) {
            return false;
        }
        Optional<Component> refusal =
                gem
                        ? Rework.setGem(
                                registries, weapon, slots.get(GEM).getItem(), button - GEM_BUTTONS)
                        : Rework.swap(
                                registries,
                                weapon,
                                slots.get(MATERIAL).getItem(),
                                parts.get(button));
        if (refusal.isPresent()) {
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
