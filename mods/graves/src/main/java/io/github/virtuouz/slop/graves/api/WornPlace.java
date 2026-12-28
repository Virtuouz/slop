package io.github.virtuouz.slop.graves.api;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * A place for one item that a mod gives players besides the inventory, such as on their back. With
 * it, what was there goes back there from a grave instead of into the inventory. See {@link
 * Graves#addPlace}.
 *
 * <p>The mod drops the item at a death by itself, where the inventory drops. What is in this place
 * must be saved in the player's own file, together with the inventory, as an attachment is.
 * Otherwise a crash could lose or double it.
 */
public interface WornPlace {
    /** The stack that is there now, or an empty one. The same stack has to drop at a death. */
    ItemStack get(ServerPlayer player);

    /**
     * Whether this stack may go there. Only asked while {@link #get} is empty, and nothing may
     * change yet. After a no it goes into the inventory.
     */
    boolean accepts(ServerPlayer player, ItemStack stack);

    /** Puts it there. Only called right after {@link #accepts} said yes, and can't refuse. */
    void put(ServerPlayer player, ItemStack stack);
}
