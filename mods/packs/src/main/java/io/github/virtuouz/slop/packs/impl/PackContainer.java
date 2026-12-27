package io.github.virtuouz.slop.packs.impl;

import java.util.function.BooleanSupplier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * An open pack, on the server. The items on the pack itself are the truth: every change is written
 * there at once, so there is nothing to save when the window closes. As soon as the pack isn't where
 * it was, this is empty and writes nothing, so nobody can take from a pack that is gone.
 */
final class PackContainer extends SimpleContainer {
    private final ItemStack pack;
    private final BooleanSupplier there;
    private final PackContents before;
    private boolean ready;

    /**
     * @param pack the stack itself, not a copy
     * @param there whether that very stack is still in its place
     */
    PackContainer(ItemStack pack, int size, BooleanSupplier there) {
        super(size);
        this.pack = pack;
        this.there = there;
        before = PackContents.of(pack);
        for (int slot = 0; slot < size; slot++) {
            super.setItem(slot, before.copyOf(slot));
        }
        ready = true;
    }

    boolean open() {
        return !pack.isEmpty() && there.getAsBoolean();
    }

    @Override
    public ItemStack getItem(int slot) {
        return ready && !open() ? ItemStack.EMPTY : super.getItem(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        return open() ? super.removeItem(slot, amount) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (!open()) {
            return ItemStack.EMPTY;
        }
        ItemStack removed = super.removeItemNoUpdate(slot);
        setChanged();
        return removed;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (!ready || !open()) {
            return;
        }
        PackContents now = PackContents.of(getItems(), before.unread());
        if (now.equals(PackContents.of(pack))) {
            return;
        }
        if (now.isEmpty()) {
            // So that an emptied pack is the same as a new one.
            pack.remove(PackItems.CONTENTS);
        } else {
            pack.set(PackItems.CONTENTS, now);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return open();
    }
}
