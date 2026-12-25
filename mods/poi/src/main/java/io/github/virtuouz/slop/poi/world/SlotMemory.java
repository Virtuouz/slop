package io.github.virtuouz.slop.poi.world;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.io.File;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Which boss slots of one dimension are used up, and which already have their guards, by the block
 * the boss stands on.
 */
final class SlotMemory extends SavedData {
    private static final String NAME = "slop_poi_slots";
    private static final String TAKEN = "taken";
    private static final String GUARDED = "guarded";

    private final LongSet taken = new LongOpenHashSet();
    private final LongSet guarded = new LongOpenHashSet();

    /** How often this has been written to disk, for the tests. */
    int writes;

    static SlotMemory of(ServerLevel level) {
        return level.getDataStorage()
                .computeIfAbsent(
                        new SavedData.Factory<>(
                                SlotMemory::new, SlotMemory::load, DataFixTypes.LEVEL),
                        NAME);
    }

    static SlotMemory load(CompoundTag tag, HolderLookup.Provider registries) {
        SlotMemory memory = new SlotMemory();
        for (long slot : tag.getLongArray(TAKEN)) {
            memory.taken.add(slot);
        }
        for (long slot : tag.getLongArray(GUARDED)) {
            memory.guarded.add(slot);
        }
        return memory;
    }

    @Override
    public void save(File file, HolderLookup.Provider registries) {
        if (isDirty()) {
            writes++;
        }
        super.save(file, registries);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray(TAKEN, taken.toLongArray());
        tag.putLongArray(GUARDED, guarded.toLongArray());
        return tag;
    }

    boolean taken(long slot) {
        return taken.contains(slot);
    }

    void take(long slot) {
        taken.add(slot);
        setDirty();
    }

    void release(long slot) {
        taken.remove(slot);
        setDirty();
    }

    /** Whether the guards still have to come; from now on they have. */
    boolean guard(long slot) {
        boolean first = guarded.add(slot);
        if (first) {
            setDirty();
        }
        return first;
    }
}
