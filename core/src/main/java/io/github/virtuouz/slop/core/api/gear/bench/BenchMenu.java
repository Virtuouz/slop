package io.github.virtuouz.slop.core.api.gear.bench;

import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A bench's slots: the item, the material that pays, a part such as a gem, and the player's
 * inventory. What lies in the first three is the player's and goes back when the screen closes,
 * however it closes.
 *
 * <p>There is no result slot, so nothing here is ever a second copy of an item: a change replaces
 * the item where it lies.
 */
public final class BenchMenu extends AbstractContainerMenu {
    public static final int ITEM = 0;
    public static final int MATERIAL = 1;
    public static final int PART = 2;
    public static final int OWN_SLOTS = 3;

    private static final int MAIN_SLOTS = 27;

    private final Container inputs = new SimpleContainer(OWN_SLOTS);
    private final ContainerLevelAccess access;
    private final Player player;

    /**
     * @param access where the bench stands; in the player's game {@link ContainerLevelAccess#NULL}
     */
    public BenchMenu(
            MenuType<BenchMenu> type, int id, Inventory inventory, ContainerLevelAccess access) {
        super(type, id);
        this.access = access;
        this.player = inventory.player;
        input(ITEM, 20, 1, stack -> !tabs(view(stack)).isEmpty());
        input(
                MATERIAL,
                40,
                inputs.getMaxStackSize(),
                stack ->
                        BenchTabs.all().values().stream()
                                .anyMatch(
                                        tab -> tab.takesMaterial(player.registryAccess(), stack)));
        input(
                PART,
                60,
                inputs.getMaxStackSize(),
                stack ->
                        BenchTabs.all().values().stream()
                                .anyMatch(tab -> tab.takesPart(player.registryAccess(), stack)));
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, 132 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 190));
        }
    }

    private void input(int index, int y, int most, Predicate<ItemStack> takes) {
        addSlot(
                new Slot(inputs, index, 15, y) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return !stack.isEmpty() && takes.test(stack);
                    }

                    @Override
                    public int getMaxStackSize() {
                        return most;
                    }
                });
    }

    /** What lies in the bench now. */
    public BenchView view() {
        return new BenchView(
                player.registryAccess(),
                slots.get(ITEM).getItem().copy(),
                slots.get(MATERIAL).getItem().copy(),
                slots.get(PART).getItem().copy(),
                player.level().isClientSide());
    }

    private BenchView view(ItemStack item) {
        return new BenchView(
                player.registryAccess(),
                item.copy(),
                ItemStack.EMPTY,
                ItemStack.EMPTY,
                player.level().isClientSide());
    }

    /** The tabs that are for this item, in their order. */
    public static List<Map.Entry<ResourceLocation, BenchTab>> tabs(BenchView view) {
        return view.item().isEmpty()
                ? List.of()
                : BenchTabs.all().entrySet().stream()
                        .filter(entry -> entry.getValue().isFor(view))
                        .sorted(BenchTabs.ORDER)
                        .toList();
    }

    /**
     * Carries out what the player chose, or does nothing. Everything comes from a player's game, so
     * everything is checked here, against what lies in the slots now.
     *
     * @param breaks what the player saw would be lost
     */
    public boolean rework(ResourceLocation tab, String row, Optional<ResourceLocation> breaks) {
        BenchTab chosen = BenchTabs.all().get(tab);
        BenchView view = view();
        if (view.client() || chosen == null || view.item().getCount() != 1 || !chosen.isFor(view)) {
            return false;
        }
        if (!(chosen.offer(view, row) instanceof BenchOffer.Change change)
                || !change.breaks().equals(breaks)) {
            return false;
        }
        slots.get(ITEM).set(change.result().copy());
        slots.get(MATERIAL).getItem().shrink(change.materials());
        slots.get(PART).getItem().shrink(change.parts());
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
            // The bench's slots take only what belongs there; else it changes rows.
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
        return player.isAlive()
                && access.evaluate(
                        (level, pos) ->
                                level == player.level()
                                        && level.getBlockState(pos).getBlock()
                                                instanceof BenchBlock bench
                                        && bench.menu() == getType()
                                        && player.canInteractWithBlock(pos, 4),
                        true);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide()) {
            clearContainer(player, inputs);
        }
    }
}
