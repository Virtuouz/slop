package io.github.virtuouz.slop.core.impl.loot;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.SlopCore;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** The kinds of loot bags of all data packs. */
public final class BagKinds extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private static volatile Map<ResourceLocation, BagKind> kinds = Map.of();

    public BagKinds() {
        super(new Gson(), "slop_loot_bag");
    }

    @Override
    public ResourceLocation getFabricId() {
        return ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "loot_bags");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager manager,
            ProfilerFiller profiler) {
        Map<ResourceLocation, BagKind> read = new TreeMap<>();
        files.forEach((id, json) ->
                BagKind.CODEC
                        .parse(JsonOps.INSTANCE, json)
                        .ifSuccess(kind -> read.put(id, kind))
                        .ifError(error ->
                                SlopCore.LOGGER.error(
                                        "Loot bag {} can't be loaded: {}", id, error.message())));
        kinds = read;
    }

    public static Optional<BagKind> get(ResourceLocation id) {
        return Optional.ofNullable(kinds.get(id));
    }

    public static Set<ResourceLocation> all() {
        return Set.copyOf(kinds.keySet());
    }
}
