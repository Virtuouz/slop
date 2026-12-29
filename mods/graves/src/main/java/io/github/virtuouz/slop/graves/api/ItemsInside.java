package io.github.virtuouz.slop.graves.api;

import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;

/**
 * How to get at what an item of a mod keeps inside, such as a backpack. The game's own containers
 * and bundles need none. See {@link Graves#addContainer}.
 */
public interface ItemsInside {
    /**
     * Shows each item in {@code holder} to {@code removes} and takes out those it says yes to. It
     * may change an item too, which then stays as changed. A stack that holds nothing this mod
     * knows of stays as it is. What is saved on the holder is replaced, never changed in place, as
     * the holder may be a copy.
     */
    void remove(ItemStack holder, Predicate<ItemStack> removes);
}
