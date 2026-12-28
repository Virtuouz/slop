package io.github.virtuouz.slop.packs.impl;

import io.github.virtuouz.slop.graves.api.Graves;
import io.github.virtuouz.slop.graves.api.WornPlace;
import io.github.virtuouz.slop.packs.SlopPacks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** From a grave a worn pack goes back onto the back. Only touched if Slop Graves is there. */
public final class PackInGrave implements WornPlace {
    private PackInGrave() {}

    public static void register() {
        Graves.addPlace(SlopPacks.id("back"), new PackInGrave());
    }

    @Override
    public ItemStack get(ServerPlayer player) {
        return WornPacks.worn(player);
    }

    @Override
    public boolean accepts(ServerPlayer player, ItemStack stack) {
        return stack.getItem() instanceof PackItem
                && stack.getCount() == 1
                && WornPacks.isFree(player);
    }

    @Override
    public void put(ServerPlayer player, ItemStack stack) {
        WornPacks.wear(player, stack);
    }
}
