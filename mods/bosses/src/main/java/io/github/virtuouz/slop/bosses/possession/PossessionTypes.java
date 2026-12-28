package io.github.virtuouz.slop.bosses.possession;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** The kinds of possession that data packs describe. */
public final class PossessionTypes extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    public static final ResourceLocation DEFAULT = SlopBosses.id("default");

    private static Map<ResourceLocation, PossessionType> types = Map.of();

    private PossessionTypes() {
        super(new Gson(), "possession");
    }

    static void register() {
        ResourceManagerHelper.get(PackType.SERVER_DATA)
                .registerReloadListener(new PossessionTypes());
    }

    /** The one with this ID, or the built-in numbers if there is no such file. */
    public static PossessionType get(ResourceLocation id) {
        return types.getOrDefault(id, PossessionType.DEFAULT);
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopBosses.id("possessions");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager resources,
            ProfilerFiller profiler) {
        Map<ResourceLocation, PossessionType> read = new HashMap<>();
        files.forEach((id, json) -> {
            DataResult<PossessionType> type = PossessionType.CODEC.parse(JsonOps.INSTANCE, json);
            // Not what could be read of it: the rest would be the usual numbers, not the file's.
            type.result().ifPresent(whole -> read.put(id, whole));
            type.error()
                    .ifPresent(error ->
                            SlopBosses.LOGGER.error(
                                    "Possession {} can't be loaded and is left out: {}",
                                    id,
                                    error.message()));
        });
        types = Map.copyOf(read);
    }
}
