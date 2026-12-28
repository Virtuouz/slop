package io.github.virtuouz.slop.graves.impl;

import com.mojang.serialization.DynamicOps;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * One stack in a grave.
 *
 * @param slot of the player's inventory it was in, or -1
 * @param place of another mod it was worn in, see {@link WornPlaces}
 * @param unread what is saved, if this game can't read it, such as an item of a mod that is
 *     missing. It is kept as it is until it can
 */
record Kept(
        int slot, @Nullable ResourceLocation place, ItemStack stack, @Nullable Tag unread) {
    static final int NO_SLOT = -1;

    Kept(int slot, ItemStack stack) {
        this(slot, null, stack, null);
    }

    /** The same from the same place, but this stack. */
    Kept with(ItemStack stack) {
        return new Kept(slot, place, stack, null);
    }

    boolean known() {
        return unread == null;
    }

    /** Whether a stack comes back from the save as it was. */
    static boolean canBeSaved(ItemStack stack, DynamicOps<Tag> ops) {
        try {
            return ItemStack.CODEC
                    .encodeStart(ops, stack)
                    .flatMap(tag -> ItemStack.CODEC.parse(ops, tag))
                    .result()
                    .filter(back -> ItemStack.matches(back, stack))
                    .isPresent();
        } catch (RuntimeException e) {
            // Another mod's part of the item.
            return false;
        }
    }

    static ListTag save(List<Kept> all, DynamicOps<Tag> ops) {
        ListTag list = new ListTag();
        for (Kept one : all) {
            CompoundTag tag = new CompoundTag();
            tag.putInt("slot", one.slot);
            if (one.place != null) {
                tag.putString("place", one.place.toString());
            }
            tag.put(
                    "item",
                    one.unread != null
                            ? one.unread
                            : ItemStack.CODEC.encodeStart(ops, one.stack).getOrThrow());
            list.add(tag);
        }
        return list;
    }

    static List<Kept> load(ListTag list, DynamicOps<Tag> ops) {
        return list.stream()
                .map(CompoundTag.class::cast)
                .map(tag -> {
                    Tag item = tag.get("item");
                    int slot = tag.getInt("slot");
                    ResourceLocation place =
                            tag.contains("place")
                                    ? ResourceLocation.tryParse(tag.getString("place"))
                                    : null;
                    return ItemStack.CODEC
                            .parse(ops, item)
                            .result()
                            .map(stack -> new Kept(slot, place, stack, null))
                            .orElseGet(() -> new Kept(slot, place, ItemStack.EMPTY, item));
                })
                .toList();
    }
}
