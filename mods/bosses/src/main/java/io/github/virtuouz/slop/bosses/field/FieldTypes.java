package io.github.virtuouz.slop.bosses.field;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** The force fields that data packs describe. */
public final class FieldTypes extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private static Map<ResourceLocation, FieldType> types = Map.of();

    private FieldTypes() {
        super(new Gson(), "force_field");
    }

    static void register() {
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new FieldTypes());
    }

    public static Optional<FieldType> get(ResourceLocation id) {
        return Optional.ofNullable(types.get(id));
    }

    static Iterable<ResourceLocation> ids() {
        return types.keySet();
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopBosses.id("force_fields");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager resources,
            ProfilerFiller profiler) {
        Map<ResourceLocation, FieldType> read = new java.util.HashMap<>();
        files.forEach((id, json) -> {
            DataResult<FieldType> type = FieldType.CODEC.parse(JsonOps.INSTANCE, json);
            // Not what could be read of it: the rest would be the usual numbers, not the file's.
            type.result().ifPresent(whole -> read.put(id, whole));
            type.error()
                    .ifPresent(error ->
                            SlopBosses.LOGGER.error(
                                    "Force field {} can't be loaded and is left out: {}",
                                    id,
                                    error.message()));
        });
        types = Map.copyOf(read);
    }
}
