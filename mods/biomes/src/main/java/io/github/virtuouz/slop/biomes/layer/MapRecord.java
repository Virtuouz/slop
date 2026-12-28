package io.github.virtuouz.slop.biomes.layer;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.biomes.SlopBiomes;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What a world's map of our biomes was made from. Land that is there keeps its biomes, so when this
 * changes, new land next to it may not fit. The log says so once.
 */
public final class MapRecord extends SavedData {
    private static final String FILE = SlopBiomes.MOD_ID + "_map";
    private static final String BIOMES = "biomes";
    private static final String SETTINGS = "settings";

    private Made made;

    /**
     * @param biomes where each may be, by id
     * @param settings those that matter for the map
     */
    public record Made(Map<String, String> biomes, String settings) {
        /** What is different now, in words. Empty if nothing is. */
        public Optional<String> changes(Made now) {
            List<String> changes = new ArrayList<>();
            add(changes, "new", now.biomes, id -> !biomes.containsKey(id));
            add(changes, "gone", biomes, id -> !now.biomes.containsKey(id));
            add(
                    changes,
                    "changed",
                    now.biomes,
                    id -> biomes.containsKey(id) && !biomes.get(id).equals(now.biomes.get(id)));
            // Without biomes, before or now, settings did nothing.
            if (!settings.equals(now.settings) && !biomes.isEmpty() && !now.biomes.isEmpty()) {
                changes.add("other settings");
            }
            return changes.isEmpty() ? Optional.empty() : Optional.of(String.join("; ", changes));
        }

        private static void add(
                List<String> changes,
                String what,
                Map<String, String> biomes,
                Predicate<String> which) {
            String ids = biomes.keySet().stream().filter(which).collect(Collectors.joining(", "));
            if (!ids.isEmpty()) {
                changes.add(what + ": " + ids);
            }
        }
    }

    private MapRecord(Made made) {
        this.made = made;
    }

    public static void check(MinecraftServer server) {
        // A world without a record was made without us, or just now.
        MapRecord record =
                server.overworld()
                        .getDataStorage()
                        .computeIfAbsent(
                                new Factory<>(
                                        () -> new MapRecord(new Made(Map.of(), "")),
                                        MapRecord::read,
                                        DataFixTypes.LEVEL),
                                FILE);
        Made now = now(server);
        if (record.made.equals(now)) {
            return;
        }
        if (server.overworld().getGameTime() > 0) {
            record.made
                    .changes(now)
                    .ifPresent(changes ->
                            SlopBiomes.LOGGER.warn(
                                    "The map of biomes from files changed ({}). Land that is there"
                                            + " stays as it is, so new land beside it may begin"
                                            + " with a hard border",
                                    changes));
        }
        record.made = now;
        record.setDirty();
    }

    private static Made now(MinecraftServer server) {
        Map<String, String> biomes = new TreeMap<>();
        for (OwnBiome own : SlopBiomes.placeable(server.registryAccess())) {
            if (!own.location().dimensions().isEmpty()) {
                String shape = own.raise() == 0 && own.shape().basin().isEmpty() ? "" : " shape " + own.shape();
                biomes.put(own.id().toString(), own.location().text() + shape);
            }
        }
        JsonObject settings = SlopBiomes.settings().toJson();
        // These two show in the list of biomes.
        settings.remove("enabled");
        settings.remove("left_out");
        return new Made(biomes, settings.toString());
    }

    private static MapRecord read(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag biomes = tag.getCompound(BIOMES);
        Map<String, String> made = new TreeMap<>();
        biomes.getAllKeys().forEach(id -> made.put(id, biomes.getString(id)));
        return new MapRecord(new Made(made, tag.getString(SETTINGS)));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag biomes = new CompoundTag();
        made.biomes.forEach(biomes::putString);
        tag.put(BIOMES, biomes);
        tag.putString(SETTINGS, made.settings);
        return tag;
    }
}
