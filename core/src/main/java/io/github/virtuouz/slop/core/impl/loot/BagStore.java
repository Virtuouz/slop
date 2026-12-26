package io.github.virtuouz.slop.core.impl.loot;

import io.github.virtuouz.slop.core.SlopCore;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** The bags of players who were dead or away, saved with the world until they are back. */
public final class BagStore extends SavedData {
    public static final String NAME = "slop_core_loot_bags";

    /** Without data fixer types, which Fabric API allows. */
    public static final SavedData.Factory<BagStore> FACTORY =
            new SavedData.Factory<>(BagStore::new, BagStore::load, null);

    private final Map<UUID, Map<ResourceLocation, Integer>> waiting = new HashMap<>();

    public static BagStore of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    void add(UUID player, ResourceLocation kind) {
        waiting.computeIfAbsent(player, id -> new TreeMap<>()).merge(kind, 1, Integer::sum);
        setDirty();
    }

    /** How many of each kind wait for a player. */
    public Map<ResourceLocation, Integer> of(UUID player) {
        return Map.copyOf(waiting.getOrDefault(player, Map.of()));
    }

    void remove(UUID player, ResourceLocation kind) {
        Map<ResourceLocation, Integer> own = waiting.get(player);
        if (own != null && own.remove(kind) != null) {
            if (own.isEmpty()) {
                waiting.remove(player);
            }
            setDirty();
        }
    }

    boolean isEmpty() {
        return waiting.isEmpty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag players = new CompoundTag();
        waiting.forEach((player, kinds) -> {
            CompoundTag own = new CompoundTag();
            kinds.forEach((kind, count) -> own.putInt(kind.toString(), count));
            players.put(player.toString(), own);
        });
        tag.put("players", players);
        return tag;
    }

    private static BagStore load(CompoundTag tag, HolderLookup.Provider registries) {
        BagStore store = new BagStore();
        CompoundTag players = tag.getCompound("players");
        for (String player : players.getAllKeys()) {
            CompoundTag own = players.getCompound(player);
            Map<ResourceLocation, Integer> kinds = new TreeMap<>();
            for (String key : own.getAllKeys()) {
                ResourceLocation kind = ResourceLocation.tryParse(key);
                if (kind != null && own.getInt(key) > 0) {
                    kinds.put(kind, own.getInt(key));
                }
            }
            try {
                if (!kinds.isEmpty()) {
                    store.waiting.put(UUID.fromString(player), kinds);
                }
            } catch (IllegalArgumentException e) {
                SlopCore.LOGGER.warn("The bags of \"{}\" are left out: not a player ID", player);
            }
        }
        return store;
    }
}
