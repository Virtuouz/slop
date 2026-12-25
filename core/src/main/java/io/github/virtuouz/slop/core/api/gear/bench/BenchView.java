package io.github.virtuouz.slop.core.api.gear.bench;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;

/**
 * What lies in a bench, as copies.
 *
 * @param item what is worked on
 * @param material what pays, by count
 * @param part what goes into the item, such as a gem
 * @param client whether the player's game asks, for its screen. It goes by the settings the server
 *     sent, and the server by its own
 */
public record BenchView(
        HolderLookup.Provider registries,
        ItemStack item,
        ItemStack material,
        ItemStack part,
        boolean client) {}
