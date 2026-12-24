package io.github.virtuouz.slop.core.impl;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.memory.Fact;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * All facts of a world, saved on the overworld. Facts are kept whether or not the mod that made
 * them is still there.
 */
public final class FactStore extends SavedData {
    public static final String NAME = "slop_core_facts";

    /** Without data fixer types, which Fabric API allows. */
    public static final SavedData.Factory<FactStore> FACTORY =
            new SavedData.Factory<>(FactStore::new, FactStore::load, null);

    private final Map<ResourceLocation, Fact> world = new TreeMap<>();
    private final Map<UUID, Map<ResourceLocation, Fact>> players = new HashMap<>();

    public static FactStore of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /**
     * @param player whose record, or null for the world's
     */
    public Fact get(@Nullable UUID player, ResourceLocation id) {
        Map<ResourceLocation, Fact> facts = player == null ? world : players.get(player);
        return facts == null ? Fact.NEVER : facts.getOrDefault(id, Fact.NEVER);
    }

    public Map<ResourceLocation, Fact> all(@Nullable UUID player) {
        Map<ResourceLocation, Fact> facts = player == null ? world : players.get(player);
        return facts == null ? Map.of() : new TreeMap<>(facts);
    }

    public Fact set(@Nullable UUID player, ResourceLocation id, long count, long now) {
        Fact old = get(player, id);
        if (count <= 0) {
            if (old.happened()) {
                (player == null ? world : players.get(player)).remove(id);
                setDirty();
            }
            return Fact.NEVER;
        }
        Fact fact = new Fact(count, old.happened() ? old.first() : now, now);
        Map<ResourceLocation, Fact> facts =
                player == null ? world : players.computeIfAbsent(player, key -> new TreeMap<>());
        facts.put(id, fact);
        setDirty();
        return fact;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("world", write(world));
        CompoundTag records = new CompoundTag();
        players.forEach((player, facts) -> {
            if (!facts.isEmpty()) {
                records.put(player.toString(), write(facts));
            }
        });
        tag.put("players", records);
        return tag;
    }

    private static CompoundTag write(Map<ResourceLocation, Fact> facts) {
        CompoundTag tag = new CompoundTag();
        facts.forEach((id, fact) -> {
            CompoundTag entry = new CompoundTag();
            entry.putLong("count", fact.count());
            entry.putLong("first", fact.first());
            entry.putLong("last", fact.last());
            tag.put(id.toString(), entry);
        });
        return tag;
    }

    private static FactStore load(CompoundTag tag, HolderLookup.Provider registries) {
        FactStore store = new FactStore();
        read(tag.getCompound("world"), store.world);
        CompoundTag records = tag.getCompound("players");
        for (String key : records.getAllKeys()) {
            try {
                Map<ResourceLocation, Fact> facts = new TreeMap<>();
                read(records.getCompound(key), facts);
                store.players.put(UUID.fromString(key), facts);
            } catch (IllegalArgumentException e) {
                SlopCore.LOGGER.warn("The facts of \"{}\" are left out: not a player ID", key);
            }
        }
        return store;
    }

    private static void read(CompoundTag tag, Map<ResourceLocation, Fact> facts) {
        for (String key : tag.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id == null) {
                SlopCore.LOGGER.warn("The fact \"{}\" is left out: not an ID", key);
                continue;
            }
            CompoundTag entry = tag.getCompound(key);
            facts.put(
                    id,
                    new Fact(
                            entry.getLong("count"), entry.getLong("first"), entry.getLong("last")));
        }
    }
}
