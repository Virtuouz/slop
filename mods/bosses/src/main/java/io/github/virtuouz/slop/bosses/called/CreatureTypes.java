package io.github.virtuouz.slop.bosses.called;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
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
import org.jetbrains.annotations.Nullable;

/** The creatures that data packs describe. */
public final class CreatureTypes extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private static Map<ResourceLocation, CreatureType> types = Map.of();

    private CreatureTypes() {
        super(new Gson(), "boss_creature");
    }

    static void register() {
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new CreatureTypes());
    }

    @Nullable
    public static CreatureType get(ResourceLocation id) {
        return types.get(id);
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopBosses.id("boss_creatures");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager resources,
            ProfilerFiller profiler) {
        Map<ResourceLocation, CreatureType> read = new HashMap<>();
        files.forEach((id, json) ->
                CreatureType.codec(id)
                        .parse(JsonOps.INSTANCE, json)
                        .ifSuccess(type -> read.put(id, type))
                        .ifError(error ->
                                SlopBosses.LOGGER.error(
                                        "The creature {} can't be called, because of a mistake in"
                                                + " its file: {}",
                                        id,
                                        error.message())));
        types = Map.copyOf(read);
    }
}
