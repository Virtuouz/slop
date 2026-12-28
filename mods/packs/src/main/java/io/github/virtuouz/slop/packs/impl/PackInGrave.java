package io.github.virtuouz.slop.packs.impl;

import io.github.virtuouz.slop.graves.api.Graves;
import io.github.virtuouz.slop.graves.api.WornPlace;
import io.github.virtuouz.slop.packs.SlopPacks;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** What Slop Graves has to know about packs. Only touched if Slop Graves is there. */
public final class PackInGrave implements WornPlace {
    private PackInGrave() {}

    public static void register() {
        Graves.addPlace(SlopPacks.id("back"), new PackInGrave());
        Graves.addContainer(PackInGrave::remove);
    }

    /** For graves: a compass to one may not stay in a pack. */
    private static void remove(ItemStack pack, Predicate<ItemStack> removes) {
        PackContents contents = pack.get(PackItems.CONTENTS);
        if (contents == null) {
            return;
        }
        List<ItemStack> items = new ArrayList<>();
        boolean changed = false;
        for (int slot = 0; slot < contents.slots(); slot++) {
            ItemStack item = contents.copyOf(slot);
            int before = ItemStack.hashItemAndComponents(item);
            if (!item.isEmpty() && removes.test(item)) {
                item = ItemStack.EMPTY;
                changed = true;
            } else {
                changed |= before != ItemStack.hashItemAndComponents(item);
            }
            items.add(item);
        }
        if (changed) {
            PackContents now = PackContents.of(items, contents.unread());
            if (now.isEmpty()) {
                pack.remove(PackItems.CONTENTS);
            } else {
                pack.set(PackItems.CONTENTS, now);
            }
        }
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
