package io.github.virtuouz.slop.bosses.field;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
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
        files.forEach((id, json) ->
                FieldType.CODEC
                        .parse(JsonOps.INSTANCE, json)
                        .resultOrPartial(
                                error -> SlopBosses.LOGGER.error("Force field {}: {}", id, error))
                        .ifPresent(type -> read.put(id, type)));
        types = Map.copyOf(read);
    }
}
