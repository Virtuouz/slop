package io.github.virtuouz.slop.armor.api.trim;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * What a trim pattern does in code, with numbers from its data file. Its numbers come in {@link
 * #STEPS} steps: for one to four pieces with the pattern, and the last one for four with the help
 * of their material.
 */
public interface TrimRule {
    int STEPS = 5;

    /** The ID it was registered with. */
    ResourceLocation type();

    /**
     * One sentence for the tooltip, with the numbers of this step.
     *
     * @param step from 1 to {@link #STEPS}
     */
    Component describe(int step);

    /** Only the number of this step, as the tooltip lists them all. */
    Component value(int step);

    /**
     * How many pieces count as having the pattern, for a rule that counts something untrimmed too.
     *
     * @param trimmed how many really have it, from 1 to 4
     * @param armor what is worn, from the head down
     */
    default int pieces(int trimmed, Iterable<ItemStack> armor) {
        return trimmed;
    }
}
