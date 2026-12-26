package io.github.virtuouz.slop.combat.client.pose;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.body.BodyFile;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

/** The body movements of the resource packs. Without its file, a movement isn't drawn. */
public final class BodyFiles extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private static Map<ResourceLocation, BodyFile> files = Map.of();
    // Those without a file, or with a broken one, that the log already names.
    private static final Set<ResourceLocation> MISSED = new HashSet<>();

    private BodyFiles() {
        super(new Gson(), "slop_combat/body");
    }

    public static void register() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(new BodyFiles());
    }

    @Nullable
    static BodyFile get(ResourceLocation id) {
        BodyFile file = files.get(id);
        if (file == null && MISSED.add(id)) {
            SlopCombat.LOGGER.error(
                    "There is no body movement {}. The game's own poses show instead.", id);
        }
        return file;
    }

    @Override
    public ResourceLocation getFabricId() {
        return ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "body_movements");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> found,
            ResourceManager resources,
            ProfilerFiller profiler) {
        Map<ResourceLocation, BodyFile> read = new HashMap<>();
        MISSED.clear();
        found.forEach((id, json) -> {
            try {
                if (!json.isJsonObject()) {
                    throw new JsonParseException("it must be an object");
                }
                read.put(id, BodyFile.read(json.getAsJsonObject()));
            } catch (JsonParseException e) {
                MISSED.add(id);
                SlopCombat.LOGGER.error(
                        "Body movement {}: {}. The game's own poses show instead.",
                        id,
                        e.getMessage());
            }
        });
        files = Map.copyOf(read);
    }
}
