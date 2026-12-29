package io.github.virtuouz.slop.core.client.fx;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.fx.FxFile;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

/**
 * The effects of all resource packs: {@code assets/<namespace>/slop_core/effect/<name>.json}. A
 * file with a mistake is left out and named in the log.
 */
final class FxFiles extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private static Map<ResourceLocation, FxFile> files = Map.of();
    private static final Set<ResourceLocation> MISSED = new HashSet<>();

    FxFiles() {
        super(new Gson(), "slop_core/effect");
    }

    /** Null, and a line in the log the first time, for an effect that is not there. */
    @Nullable
    static FxFile get(ResourceLocation id) {
        FxFile file = files.get(id);
        if (file == null && MISSED.add(id)) {
            SlopCore.LOGGER.warn("There is no effect {}, or its file has a mistake", id);
        }
        return file;
    }

    @Override
    public ResourceLocation getFabricId() {
        return ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "effects");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> read,
            ResourceManager resources,
            ProfilerFiller profiler) {
        Map<ResourceLocation, FxFile> good = new HashMap<>();
        read.forEach((id, json) -> {
            try {
                good.put(id, FxFile.read(id.toString(), json));
            } catch (FxMistake mistake) {
                SlopCore.LOGGER.error("Effect {}: {}", id, mistake.getMessage());
            } catch (RuntimeException broken) {
                // Whatever a file holds, it must not stop the game.
                SlopCore.LOGGER.error("Effect {} can't be read", id, broken);
            }
        });
        files = Map.copyOf(good);
        MISSED.clear();
        FxClient.filesChanged();
    }
}
