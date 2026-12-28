package io.github.virtuouz.slop.packs.impl;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * What is in a pack. Kept on the item, and never changed: every change is a new one.
 *
 * <p>The game's own component for this loses everything in it as soon as one item can't be read,
 * because its mod is missing. Here such an item stays as it is saved, in its slot, until it can be.
 */
public final class PackContents {
    public static final PackContents EMPTY = new PackContents(List.of(), Map.of());

    private record Entry(int slot, Either<ItemStack, CompoundTag> item) {
        static final Codec<Entry> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.intRange(0, 255)
                                                .fieldOf("slot")
                                                .forGetter(Entry::slot),
                                        Codec.either(ItemStack.CODEC, CompoundTag.CODEC)
                                                .fieldOf("item")
                                                .forGetter(Entry::item))
                                .apply(i, Entry::new));
    }

    static final Codec<PackContents> CODEC =
            Entry.CODEC.listOf().xmap(PackContents::read, PackContents::entries);

    static final StreamCodec<RegistryFriendlyByteBuf, PackContents> STREAM_CODEC =
            StreamCodec.composite(
                    ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()),
                    contents -> contents.items,
                    ByteBufCodecs.map(
                            HashMap::new, ByteBufCodecs.VAR_INT, ByteBufCodecs.COMPOUND_TAG),
                    contents -> new HashMap<>(contents.unread),
                    PackContents::new);

    // Without empty ones at the end, so that equal contents are equal.
    private final List<ItemStack> items;
    private final Map<Integer, CompoundTag> unread;
    private final int hash;

    private PackContents(List<ItemStack> items, Map<Integer, CompoundTag> unread) {
        int size = items.size();
        while (size > 0 && items.get(size - 1).isEmpty()) {
            size--;
        }
        this.items = List.copyOf(items.subList(0, size));
        this.unread = Map.copyOf(unread);
        int hash = this.unread.hashCode();
        for (ItemStack item : this.items) {
            hash = hash * 31 + ItemStack.hashItemAndComponents(item);
        }
        this.hash = hash;
    }

    /** With copies of these. */
    static PackContents of(List<ItemStack> items, Map<Integer, CompoundTag> unread) {
        return new PackContents(items.stream().map(ItemStack::copy).toList(), unread);
    }

    private static PackContents read(List<Entry> entries) {
        List<ItemStack> items = new ArrayList<>();
        Map<Integer, CompoundTag> unread = new HashMap<>();
        for (Entry entry : entries) {
            while (items.size() <= entry.slot) {
                items.add(ItemStack.EMPTY);
            }
            entry.item
                    .ifLeft(item -> items.set(entry.slot, item))
                    .ifRight(tag -> unread.put(entry.slot, tag));
        }
        return new PackContents(items, unread);
    }

    private List<Entry> entries() {
        List<Entry> entries = new ArrayList<>();
        for (int slot = 0; slot < items.size(); slot++) {
            if (!items.get(slot).isEmpty()) {
                entries.add(new Entry(slot, Either.left(items.get(slot))));
            }
        }
        unread.forEach((slot, tag) -> entries.add(new Entry(slot, Either.right(tag))));
        return entries;
    }

    public static PackContents of(ItemStack pack) {
        return pack.getOrDefault(PackItems.CONTENTS, EMPTY);
    }

    public boolean isEmpty() {
        return items.isEmpty() && unread.isEmpty();
    }

    /** A copy of what is in this slot. */
    ItemStack copyOf(int slot) {
        return slot < items.size() ? items.get(slot).copy() : ItemStack.EMPTY;
    }

    /** Copies of all there is. */
    public Stream<ItemStack> copies() {
        return items.stream().filter(item -> !item.isEmpty()).map(ItemStack::copy);
    }

    /** Items of missing mods, by slot. */
    Map<Integer, CompoundTag> unread() {
        return unread;
    }

    /** One more than the last slot with something in it. */
    int slots() {
        Optional<Integer> last = unread.keySet().stream().max(Integer::compare);
        return Math.max(items.size(), last.map(slot -> slot + 1).orElse(0));
    }

    @Override
    public boolean equals(Object other) {
        return this == other
                || other instanceof PackContents that
                        && hash == that.hash
                        && same(items, that.items)
                        && unread.equals(that.unread);
    }

    private static boolean same(List<ItemStack> some, List<ItemStack> others) {
        if (some.size() != others.size()) {
            return false;
        }
        for (int i = 0; i < some.size(); i++) {
            if (!ItemStack.matches(some.get(i), others.get(i))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return "PackContents" + items + unread;
    }
}
