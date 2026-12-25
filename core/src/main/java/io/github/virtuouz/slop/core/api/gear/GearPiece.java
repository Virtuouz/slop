package io.github.virtuouz.slop.core.api.gear;

import java.util.List;
import net.minecraft.world.item.ItemStack;

/** One thing a player holds or wears, as the core needs to know it. */
public interface GearPiece {
    GearSlot slot();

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
}
