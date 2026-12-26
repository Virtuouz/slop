package io.github.virtuouz.slop.bosses.lives;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The files that say which lives a boss has, {@code data/<namespace>/boss_lives/<boss>.json}. A
 * boss without one has a single life. A broken file is named in the log and left out.
 */
public final class LivesFiles extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private static volatile Map<ResourceLocation, List<Life>> files = Map.of();

    private LivesFiles() {
        super(new Gson(), "boss_lives");
    }

    public static void register() {
        FormCall.register();
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new LivesFiles());
    }

    /** The lives of a file, or empty if there is none that can be read. */
    public static List<Life> get(ResourceLocation id) {
        return files.getOrDefault(id, List.of());
    }

    public static List<ResourceLocation> all() {
        return files.keySet().stream().sorted().toList();
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopBosses.id("boss_lives");
    }

    /** Reads one file. */
    static DataResult<List<Life>> read(ResourceLocation id, JsonElement json) {
        return Life.CODEC.parse(JsonOps.INSTANCE, json).flatMap(lives -> check(id, lives));
    }

    /** A life that names no boss is one of the boss that the file is named after. */
    private static DataResult<List<Life>> check(ResourceLocation id, List<Life> lives) {
        BossKind kind = Life.kind(id);
        Optional<String> problem =
                kind == null
                        ? Optional.empty()
                        : lives.stream()
                                .filter(life -> life.boss().isEmpty())
                                .flatMap(life -> life.problem(kind).stream())
                                .findFirst();
        return problem.map(what -> DataResult.<List<Life>>error(() -> what))
                .orElse(DataResult.success(lives));
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> found,
            ResourceManager manager,
            ProfilerFiller profiler) {
        Map<ResourceLocation, List<Life>> read = new HashMap<>();
        found.forEach((id, json) ->
                read(id, json)
                        .ifSuccess(lives -> read.put(id, List.copyOf(lives)))
                        .ifError(error ->
                                SlopBosses.LOGGER.error(
                                        "The lives of {} can't be loaded: {}",
                                        id,
                                        error.message())));
        files = Map.copyOf(read);
    }
}
