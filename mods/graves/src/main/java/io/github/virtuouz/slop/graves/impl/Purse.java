package io.github.virtuouz.slop.graves.impl;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/** Paying in emeralds and blocks of them. Worked out before anything is taken. */
final class Purse {
    private static final int BLOCK = 9;

    /**
     * @param slots the inventory once it is paid, or null if it can't be
     * @param poor whether there is too little. Else there is no room for the change
     */
    record Plan(@Nullable List<ItemStack> slots, boolean poor) {
        void apply(Inventory inventory) {
            for (int i = 0; i < slots.size(); i++) {
                if (!ItemStack.matches(inventory.getItem(i), slots.get(i))) {
                    inventory.setItem(i, slots.get(i));
                }
            }
        }
    }

    private Purse() {}

    static int emeralds(List<ItemStack> slots) {
        return count(slots, Items.EMERALD) + BLOCK * count(slots, Items.EMERALD_BLOCK);
    }

    static List<ItemStack> slots(Inventory inventory) {
        List<ItemStack> slots = new ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            slots.add(inventory.getItem(i).copy());
        }
        return slots;
    }

    /**
     * Single emeralds first, then as few blocks as it takes, with change.
     *
     * @param ordinary how many slots take any item, the first ones
     */
    static Plan pay(List<ItemStack> now, int ordinary, int price) {
        if (emeralds(now) < price) {
            return new Plan(null, true);
        }
        List<ItemStack> slots = new ArrayList<>(now.stream().map(ItemStack::copy).toList());
        int single = Math.min(price, count(slots, Items.EMERALD));
        int blocks = Math.ceilDiv(price - single, BLOCK);
        take(slots, Items.EMERALD, single);
        take(slots, Items.EMERALD_BLOCK, blocks);
        int change = single + BLOCK * blocks - price;
        if (change > 0) {
            // All single emeralds are gone then, so there is no stack to add it to.
            for (int i = 0; i < ordinary; i++) {
                if (slots.get(i).isEmpty()) {
                    slots.set(i, new ItemStack(Items.EMERALD, change));
                    return new Plan(slots, false);
                }
            }
            return new Plan(null, false);
        }
        return new Plan(slots, false);
    }

    private static int count(List<ItemStack> slots, Item item) {
        return slots.stream()
                .filter(stack -> isPlain(stack, item))
                .mapToInt(ItemStack::getCount)
                .sum();
    }

    /** Not one that somebody has named or that a mod has made into something else. */
    private static boolean isPlain(ItemStack stack, Item item) {
        return stack.is(item) && stack.getComponentsPatch().isEmpty();
    }

    private static void take(List<ItemStack> slots, Item item, int count) {
        for (int i = 0; i < slots.size() && count > 0; i++) {
            ItemStack stack = slots.get(i);
            if (isPlain(stack, item)) {
                int taken = Math.min(count, stack.getCount());
                count -= taken;
                stack.shrink(taken);
                if (stack.isEmpty()) {
                    slots.set(i, ItemStack.EMPTY);
                }
            }
        }
    }
}
