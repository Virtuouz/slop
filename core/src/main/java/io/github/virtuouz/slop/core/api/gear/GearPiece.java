package io.github.virtuouz.slop.core.api.gear;

import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** One thing a player holds or wears, as the core needs to know it. */
public interface GearPiece {
    GearSlot slot();

    /** Gem files can distinguish weapons whose effects share one slot. */
    default GearSlot gemSlot() {
        return slot();
    }

    ItemStack stack();

    /**
     * Its rolled effects, each with the strength it has on this piece alone. Asked often, so the
     * answer should cost little for a piece without effects.
     */
    List<GearEffect> effects();

    /**
     * Whether the item's own attribute modifiers already give its stat boosts. If not, the core
     * gives them to the player while the piece is worn.
     */
    default boolean carriesBoosts() {
        return false;
    }

    /** The gems set in it, in order. */
    default List<ResourceLocation> gems() {
        return List.of();
    }

    /** How many of its gems can be at work. */
    default int gemSlots() {
        return 0;
    }

    /** Used up: its gems sleep until it is repaired. */
    default boolean broken() {
        return false;
    }

    /**
     * Why none of its gems act just now, as the end of a key {@code
     * tooltip.slop_weapons.asleep.<why>}.
     */
    default Optional<String> gemsBlocked() {
        return Optional.empty();
    }
}
