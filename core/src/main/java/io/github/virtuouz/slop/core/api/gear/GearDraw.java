package io.github.virtuouz.slop.core.api.gear;

import net.minecraft.core.HolderLookup;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * The one draw of items that exist without the mod, such as vanilla's. The core asks where an item
 * is made or found and nowhere else, so what comes up empty needs no mark. See {@link
 * GearMod#draw}.
 */
public interface GearDraw {
    /**
     * Gives the stack its roll, or leaves it exactly as it is. Asked for every item, on the server.
     */
    void draw(
            ItemStack stack,
            GearSource source,
            HolderLookup.Provider registries,
            RandomSource random);

    /**
     * Gives the stack its roll for sure, if it can have one. Asked for when chance has decided
     * already.
     */
    default void roll(
            ItemStack stack,
            GearSource source,
            HolderLookup.Provider registries,
            RandomSource random) {
        draw(stack, source, registries, random);
    }

    /** Whether crafting something out of this makes nothing new, such as when repairing. */
    boolean isGear(ItemStack ingredient);
}
