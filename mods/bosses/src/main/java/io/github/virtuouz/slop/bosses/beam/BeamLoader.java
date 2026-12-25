package io.github.virtuouz.slop.bosses.beam;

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

/** Reads the beam files of all data packs. A broken one is named in the log and left out. */
final class BeamLoader extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    static final ResourceLocation ID = SlopBosses.id("beams");

    private final HolderLookup.Provider registries;

    BeamLoader(HolderLookup.Provider registries) {
        super(new Gson(), "slop_beam");
        this.registries = registries;
    }

    @Override
    public ResourceLocation getFabricId() {
        return ID;
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager manager,
            ProfilerFiller profiler) {
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        Map<ResourceLocation, BeamDefinition> read = new HashMap<>();
        files.forEach((id, json) ->
                BeamDefinition.CODEC
                        .parse(ops, json)
                        .ifSuccess(beam -> read.put(id, beam))
                        .ifError(error ->
                                SlopBosses.LOGGER.error(
                                        "Beam {} can't be loaded: {}", id, error.message())));
        GreatBeams.loaded(Map.copyOf(read));
    }
}
