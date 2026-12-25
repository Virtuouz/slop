package io.github.virtuouz.slop.armor.impl.trim;

import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * One pattern a player wears.
 *
 * @param pieces on how many pieces
 * @param step which of its numbers counts, from 1 to 5
 * @param helping the materials whose condition holds; one of them is enough for the extra step
 */
public record Worn(
        ResourceLocation pattern,
        PatternData data,
        int pieces,
        int step,
        List<ResourceLocation> helping) {}
