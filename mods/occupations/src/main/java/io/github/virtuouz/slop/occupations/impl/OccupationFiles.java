package io.github.virtuouz.slop.occupations.impl;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The occupations of all data packs. One that can't be read is left out, with a line in the log.
 */
public final class OccupationFiles extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private static volatile SortedMap<ResourceLocation, Occupation> loaded =
            Collections.emptySortedMap();

    public OccupationFiles() {
        super(new Gson(), "slop_occupation");
    }

    /** By their IDs, in a fixed order. */
    static SortedMap<ResourceLocation, Occupation> all() {
        return loaded;
    }

    static Optional<Occupation> get(ResourceLocation id) {
        return Optional.ofNullable(loaded.get(id));
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopOccupations.id("files");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager manager,
            ProfilerFiller profiler) {
        SortedMap<ResourceLocation, Occupation> read = new TreeMap<>();
        files.forEach((id, json) -> {
            DataResult<Occupation> occupation = Occupation.CODEC.parse(JsonOps.INSTANCE, json);
            // Not what could be read of one with a mistake: half an occupation surprises more.
            occupation.result().ifPresent(whole -> read.put(id, whole));
            occupation
                    .error()
                    .ifPresent(error ->
                            SlopOccupations.LOGGER.error(
                                    "Occupation {} can't be loaded and is left out: {}",
                                    id,
                                    error.message()));
        });
        loaded = Collections.unmodifiableSortedMap(read);
    }
}
