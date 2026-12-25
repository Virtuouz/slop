package io.github.virtuouz.slop.core.api.gear.bench;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * One thing that can be changed about an item, such as its blade or its gems. It answers questions,
 * the same on the server and in the player's game, and never changes a stack: only the core does.
 *
 * <p>See {@link Benches#register}, and {@link GemTab} for gems.
 */
public interface BenchTab {
    /** Its place among the item's tabs, the lowest first. Gems have 30. */
    int order();

    Component name();

    /** What it is for, such as "a weapon", for "Put a weapon in the upper slot." */
    Component gear();

    /** All that its offers may change. Nothing of {@link Benches#KEPT} can be in it. */
    BenchChanges changes();

    /**
     * Whether an offer may turn the item into this other one, such as a hammer into a mace. Without
     * it an offer that makes another item is refused. Everything stored on the item has to come
     * along, as {@link ItemStack#transmuteCopy} does it, except what {@link #changes} names.
     */
    default boolean makes(ItemStack item, Item other) {
        return false;
    }

    /** Whether the item gets this tab. What no tab is for can't be put in. */
    boolean isFor(BenchView view);

    /** Whether this can ever pay for something here. */
    default boolean takesMaterial(HolderLookup.Provider registries, ItemStack stack) {
        return false;
    }

    /** Whether this can ever go into an item here. */
    default boolean takesPart(HolderLookup.Provider registries, ItemStack stack) {
        return false;
    }

    List<BenchRow> rows(BenchView view);

    /** Said while no row is chosen, or why there is none. */
    Component prompt(BenchView view);

    /** What the button says, with the chosen row if there is one. */
    Component action(BenchView view, Optional<String> row);

    /**
     * What choosing this row does. The player's game asks for the preview whenever something in the
     * slots changed, and the server when the button is pressed. So it must not depend on chance.
     *
     * @param row comes from a player's game, so it can be anything
     */
    BenchOffer offer(BenchView view, String row);
}
