package io.github.virtuouz.slop.bosses.wound;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** Reads the Wounds of all data packs. A broken one is named in the log and left out. */
final class WoundLoader extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    WoundLoader() {
        super(new Gson(), "slop_wound");
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopBosses.id("wounds");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager manager,
            ProfilerFiller profiler) {
        Map<ResourceLocation, WoundLook> read = new HashMap<>();
        files.forEach((id, json) ->
                WoundLook.CODEC
                        .parse(JsonOps.INSTANCE, json)
                        .ifSuccess(look -> read.put(id, look))
                        .ifError(error ->
                                SlopBosses.LOGGER.error(
                                        "Wound {} can't be loaded: {}", id, error.message())));
        Wounds.loaded(Map.copyOf(read));
    }
}
