package io.github.virtuouz.slop.core.api.loot;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * A drop as a wish, not an item. Whoever answers it decides what the fields allow.
 *
 * @param minTier lowest tier, from 1
 * @param maxTier highest tier, up to 5
 * @param type only this type of item
 * @param pool only items from this loot pool
 * @param named this named item
 */
public record LootRequest(
        int minTier,
        int maxTier,
        Optional<ResourceLocation> type,
        Optional<ResourceLocation> pool,
        Optional<ResourceLocation> named) {}
