package io.github.virtuouz.slop.core.api.gear.gem;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * One gem at work for a player.
 *
 * @param gem the ID of the gem
 * @param weapon the weapon it sits in
 */
public record GemContext(ServerPlayer owner, ResourceLocation gem, ItemStack weapon) {}
