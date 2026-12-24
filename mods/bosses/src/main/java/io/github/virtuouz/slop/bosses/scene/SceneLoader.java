package io.github.virtuouz.slop.bosses.scene;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** Reads the scene files of all data packs. A broken one is named in the log and left out. */
final class SceneLoader extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private final HolderLookup.Provider registries;

    SceneLoader(HolderLookup.Provider registries) {
        super(new Gson(), "slop_scene");
        this.registries = registries;
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopBosses.id("scenes");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager manager,
            ProfilerFiller profiler) {
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        Map<ResourceLocation, SceneDefinition> read = new HashMap<>();
        files.forEach((id, json) ->
                SceneDefinition.CODEC
                        .parse(ops, json)
                        .ifSuccess(scene -> read.put(id, scene))
                        .ifError(error ->
                                SlopBosses.LOGGER.error(
                                        "Scene {} can't be loaded: {}", id, error.message())));
        Scenes.loaded(Map.copyOf(read));
    }
}
