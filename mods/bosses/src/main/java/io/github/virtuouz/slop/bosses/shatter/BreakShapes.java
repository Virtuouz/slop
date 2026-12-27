package io.github.virtuouz.slop.bosses.shatter;

import com.google.gson.JsonParseException;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/** The shapes of all data packs. A file with a mistake is refused as a whole. */
final class BreakShapes implements SimpleSynchronousResourceReloadListener {
    private static final String FOLDER = "arena_break";

    private static Map<ResourceLocation, BreakShape> shapes = Map.of();
    private static Map<ResourceLocation, String> refused = Map.of();

    static void register() {
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new BreakShapes());
    }

    static Collection<ResourceLocation> names() {
        TreeSet<ResourceLocation> names = new TreeSet<>(shapes.keySet());
        names.addAll(refused.keySet());
        return names;
    }

    static BreakShape get(ResourceLocation id) {
        BreakShape shape = shapes.get(id);
        if (shape == null) {
            throw new JsonParseException(
                    refused.getOrDefault(id, "there is no part of an arena called " + id));
        }
        return shape;
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopBosses.id(FOLDER);
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        Map<ResourceLocation, BreakShape> read = new HashMap<>();
        Map<ResourceLocation, String> wrong = new HashMap<>();
        for (Map.Entry<ResourceLocation, Resource> file :
                manager.listResources(FOLDER, path -> path.getPath().endsWith(".json"))
                        .entrySet()) {
            String path = file.getKey().getPath();
            ResourceLocation id =
                    file.getKey().withPath(path.substring(FOLDER.length() + 1, path.length() - 5));
            try (var reader = file.getValue().openAsReader()) {
                BreakShape shape =
                        BreakShape.parse(id, reader.lines().collect(Collectors.joining("\n")));
                // Now, and not in the middle of a fight.
                shape.chunks();
                read.put(id, shape);
            } catch (IOException | RuntimeException e) {
                SlopBosses.LOGGER.error("Refused the arena part {}", id, e);
                wrong.put(id, "the arena part " + id + " has a mistake: " + e.getMessage());
            }
        }
        shapes = read;
        refused = wrong;
    }
}
