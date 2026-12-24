package io.github.virtuouz.slop.bosses.reset;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.io.IOException;
import java.io.Reader;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/** The area files of the loaded data packs. */
final class ArenaAreas implements SimpleSynchronousResourceReloadListener {
    private static final String FOLDER = "arena_reset";

    private static Map<ResourceLocation, ArenaArea> areas = Map.of();
    private static Map<ResourceLocation, String> broken = Map.of();

    static void register() {
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new ArenaAreas());
    }

    static Collection<ResourceLocation> names() {
        TreeSet<ResourceLocation> names = new TreeSet<>(areas.keySet());
        names.addAll(broken.keySet());
        return names;
    }

    static ArenaArea get(ResourceLocation id) {
        ArenaArea area = areas.get(id);
        if (area == null) {
            throw new JsonParseException(broken.getOrDefault(id, "there is no arena area " + id));
        }
        return area;
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopBosses.id(FOLDER);
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        Map<ResourceLocation, ArenaArea> read = new HashMap<>();
        Map<ResourceLocation, String> refused = new HashMap<>();
        for (Map.Entry<ResourceLocation, Resource> file :
                manager.listResources(FOLDER, path -> path.getPath().endsWith(".json"))
                        .entrySet()) {
            String path = file.getKey().getPath();
            ResourceLocation id =
                    file.getKey().withPath(path.substring(FOLDER.length() + 1, path.length() - 5));
            try (Reader reader = file.getValue().openAsReader()) {
                read.put(id, ArenaArea.parse(id, JsonParser.parseReader(reader)));
            } catch (IOException | RuntimeException e) {
                SlopBosses.LOGGER.error("Refused the arena area {}", id, e);
                refused.put(id, "the arena area " + id + " has a mistake: " + e.getMessage());
            }
        }
        areas = read;
        broken = refused;
    }
}
