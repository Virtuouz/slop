package io.github.virtuouz.slop.core.api.gear;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * A new roll at the anvil, for a price that never changes. Nothing is rolled until the result is
 * taken: what the anvil shows before is a stand-in, so there is nothing to look up and nothing to
 * try again for free. The core does the anvil's part; see {@link GearMod#reroll}.
 */
public interface GearReroll {
    /**
     * The mod's own component that marks a stand-in, which it registers itself, persistent and
     * synchronized.
     */
    DataComponentType<Unit> preview();

    /**
     * Whether the anvil rolls this item anew for this material, including that enough of it is
     * there. Asked on both sides.
     */
    boolean accepts(Player player, ItemStack gear, ItemStack material);

    /** Whether the second slot still holds the price. */
    boolean paid(ItemStack material, int count);

    /** How many of the second slot's items it takes. */
    int materials(Player player);

    int levels(Player player);

    /** Takes off the stand-in, a copy of the item, everything that is about to change. */
    void hide(Player player, ItemStack standIn);

    /** Rolls a stand-in that is being taken. On the server. */
    void roll(Player player, ItemStack standIn);
}
