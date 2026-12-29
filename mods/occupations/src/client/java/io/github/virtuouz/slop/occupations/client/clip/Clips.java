package io.github.virtuouz.slop.occupations.client.clip;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** All clips by name. A resource pack can replace each. */
public final class Clips {
    private static final FileToIdConverter FILES = FileToIdConverter.json("occupied/clip");

    private static final Clip NONE =
            Clip.read(
                    JsonParser.parseString("{\"length\": 1, \"keys\": [{\"at\": 0}]}")
                            .getAsJsonObject());

    private static Map<ResourceLocation, Clip> clips = Map.of();

    private Clips() {}

    public static void reload(ResourceManager resources) {
        Map<ResourceLocation, Clip> found = new HashMap<>();
        FILES.listMatchingResources(resources)
                .forEach((file, resource) -> {
                    try (Reader reader = resource.openAsReader()) {
                        JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                        found.put(FILES.fileToId(file), Clip.read(json));
                    } catch (IOException | RuntimeException e) {
                        SlopOccupations.LOGGER.error("Can't read the clip {}", file, e);
                    }
                });
        clips = Map.copyOf(found);
    }

    static Clip get(String name) {
        return clips.getOrDefault(SlopOccupations.id(name), NONE);
    }
}
