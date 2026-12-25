package io.github.virtuouz.slop.core.impl;

import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/** The gates an operator opened or closed by hand, saved on the overworld. */
public final class GateStore extends SavedData {
    public static final String NAME = "slop_core_gates";

    public static final SavedData.Factory<GateStore> FACTORY =
            new SavedData.Factory<>(GateStore::new, GateStore::load, null);

    private final Map<ResourceLocation, Boolean> set = new TreeMap<>();

    public static GateStore of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** True or false for a gate held open or closed, null if its data decides. */
    public @Nullable Boolean get(ResourceLocation gate) {
        return set.get(gate);
    }

    public void set(ResourceLocation gate, @Nullable Boolean open) {
        if (open == null) {
            set.remove(gate);
        } else {
            set.put(gate, open);
        }
        setDirty();
    }

    Map<ResourceLocation, Boolean> all() {
        return new TreeMap<>(set);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag gates = new CompoundTag();
        set.forEach((gate, open) -> gates.putBoolean(gate.toString(), open));
        tag.put("gates", gates);
        return tag;
    }

    private static GateStore load(CompoundTag tag, HolderLookup.Provider registries) {
        GateStore store = new GateStore();
        CompoundTag gates = tag.getCompound("gates");
        for (String key : gates.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null) {
                store.set.put(id, gates.getBoolean(key));
            }
        }
        return store;
    }
}
