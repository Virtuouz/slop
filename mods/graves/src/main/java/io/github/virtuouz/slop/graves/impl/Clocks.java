package io.github.virtuouz.slop.graves.impl;

import com.mojang.serialization.DynamicOps;
import io.github.virtuouz.slop.core.api.event.LastCamp;
import io.github.virtuouz.slop.core.api.gear.score.GearWorth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What changes all the time or may be lost without harm, saved with the world: the time that graves
 * have left, and what nobody picked up of the last one that popped. A crash gives graves back a few
 * minutes.
 */
public final class Clocks extends SavedData {
    private static final String NAME = "slop_graves";

    /** Of the last grave that popped. */
    private record Last(UUID grave, List<Lost> lost) {}

    private record Lost(UUID drop, List<UUID> origins, ItemStack stack) {}

    Optional<LastCamp.Offer> offer(UUID owner, UUID grave, HolderLookup.Provider registries) {
        Last of = last.get(owner);
        if (of == null || !of.grave.equals(grave)) return Optional.empty();
        return of.lost.stream()
                .filter(l -> !l.drop.equals(Util.NIL_UUID))
                // Random entity UUIDs give a stable draw among equal stacks.
                .filter(l -> l.stack.getCount() == l.origins.size())
                .max(
                        Comparator.comparingDouble(
                                        (Lost l) -> GearWorth.of(l.stack, registries).orElse(-1))
                                .thenComparing(l -> l.stack.getRarity())
                                .thenComparing(Lost::drop))
                .map(l -> new LastCamp.Offer(grave, l.drop, l.stack.copy()));
    }

    String receipt(UUID owner, UUID drop) {
        var loss =
                last.get(owner).lost.stream()
                        .filter(l -> l.drop.equals(drop))
                        .findFirst()
                        .orElseThrow();
        return String.join("\n", loss.origins.stream().map(UUID::toString).toList());
    }

    void returned(UUID owner, UUID drop) {
        Last of = last.get(owner);
        if (of != null && of.lost.removeIf(l -> l.drop.equals(drop) || l.origins.contains(drop)))
            setDirty();
    }

    private final Map<UUID, Integer> left = new HashMap<>();
    private final Map<UUID, Last> last = new HashMap<>();
    // Graves whose compass was taken from somebody, until the owner is here to get another.
    private final Set<UUID> compasses = new HashSet<>();

    static Clocks of(MinecraftServer server) {
        return server.overworld()
                .getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(Clocks::new, Clocks::load, null), NAME);
    }

    int left(GraveRecord grave) {
        return grave.state() == GraveRecord.State.STANDING
                ? left.getOrDefault(grave.id(), grave.whole())
                : 0;
    }

    void set(UUID grave, int ticks) {
        left.put(grave, ticks);
        setDirty();
    }

    void forget(UUID grave) {
        if (left.remove(grave) != null) {
            setDirty();
        }
    }

    void keep(Set<UUID> graves) {
        if (left.keySet().retainAll(graves)) {
            setDirty();
        }
    }

    Set<UUID> takenCompasses() {
        return Set.copyOf(compasses);
    }

    void compassTaken(UUID grave) {
        if (compasses.add(grave)) {
            setDirty();
        }
    }

    void compassReturned(UUID grave) {
        if (compasses.remove(grave)) {
            setDirty();
        }
    }

    void popped(UUID owner, UUID grave) {
        last.put(owner, new Last(grave, new ArrayList<>()));
        setDirty();
    }

    void addLost(UUID owner, UUID grave, UUID drop, List<UUID> origins, ItemStack stack) {
        Last of = last.get(owner);
        if (of != null && of.grave.equals(grave)) {
            of.lost.add(new Lost(drop, List.copyOf(origins), stack.copy()));
            setDirty();
        }
    }

    public List<ItemStack> lost(UUID owner) {
        Last of = last.get(owner);
        return of == null ? List.of() : of.lost.stream().map(l -> l.stack.copy()).toList();
    }

    public ItemStack takeLost(UUID owner, int index) {
        Last of = last.get(owner);
        if (of == null) {
            throw new IndexOutOfBoundsException(index);
        }
        ItemStack stack = of.lost.remove(index).stack;
        setDirty();
        return stack;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        DynamicOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        CompoundTag times = new CompoundTag();
        left.forEach((grave, ticks) -> times.putInt(grave.toString(), ticks));
        tag.put("left", times);
        ListTag owners = new ListTag();
        last.forEach((owner, of) -> {
            CompoundTag one = new CompoundTag();
            one.putUUID("owner", owner);
            one.putUUID("grave", of.grave);
            ListTag lost = new ListTag();
            for (Lost item : of.lost) {
                if (!Kept.canBeSaved(item.stack, ops)) continue;
                var saved =
                        Kept.save(List.of(new Kept(Kept.NO_SLOT, item.stack)), ops).getCompound(0);
                saved.putUUID("drop", item.drop);
                var origins = new ListTag();
                item.origins.forEach(id -> origins.add(StringTag.valueOf(id.toString())));
                saved.put("origins", origins);
                lost.add(saved);
            }
            one.put("lost", lost);
            owners.add(one);
        });
        tag.put("last", owners);
        ListTag taken = new ListTag();
        compasses.forEach(grave -> taken.add(StringTag.valueOf(grave.toString())));
        tag.put("compasses", taken);
        return tag;
    }

    static Clocks load(CompoundTag tag, HolderLookup.Provider registries) {
        DynamicOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        Clocks clocks = new Clocks();
        CompoundTag times = tag.getCompound("left");
        for (String grave : times.getAllKeys()) {
            clocks.left.put(UUID.fromString(grave), times.getInt(grave));
        }
        for (Tag entry : tag.getList("last", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) entry;
            List<Lost> lost = new ArrayList<>();
            var saved = one.getList("lost", Tag.TAG_COMPOUND);
            var items = Kept.load(saved, ops);
            for (int i = 0; i < items.size(); i++) {
                var item = items.get(i);
                var data = saved.getCompound(i);
                if (item.known()) {
                    var id = data.hasUUID("drop") ? data.getUUID("drop") : Util.NIL_UUID;
                    var origins =
                            data.getList("origins", Tag.TAG_STRING).stream()
                                    .map(t -> UUID.fromString(t.getAsString()))
                                    .toList();
                    lost.add(
                            new Lost(
                                    id,
                                    origins.isEmpty()
                                            ? Collections.nCopies(item.stack().getCount(), id)
                                            : origins,
                                    item.stack()));
                }
            }
            clocks.last.put(one.getUUID("owner"), new Last(one.getUUID("grave"), lost));
        }
        tag.getList("compasses", Tag.TAG_STRING)
                .forEach(one -> clocks.compasses.add(UUID.fromString(one.getAsString())));
        return clocks;
    }
}
