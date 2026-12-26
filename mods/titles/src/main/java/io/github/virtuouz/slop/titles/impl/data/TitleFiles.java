package io.github.virtuouz.slop.titles.impl.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.Reader;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reads the files under {@code titles/}, and is their checker: a broken one is named with its
 * reason and left out, and so is what needs it.
 */
public final class TitleFiles {
    /** A file that is left out. */
    public record Problem(String kind, ResourceLocation id, String reason) {
        @Override
        public String toString() {
            return "titles/" + kind + " " + id + ": " + reason;
        }
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("slop_titles");

    private TitleFiles() {}

    /** The files of one kind, not yet understood. */
    public static Map<ResourceLocation, JsonElement> read(
            ResourceManager resources, String kind, BiConsumer<ResourceLocation, String> broken) {
        String folder = "titles/" + kind;
        Map<ResourceLocation, JsonElement> files = new TreeMap<>();
        resources
                .listResources(folder, file -> file.getPath().endsWith(".json"))
                .forEach((file, resource) -> {
                    String path = file.getPath();
                    ResourceLocation id =
                            file.withPath(
                                    path.substring(
                                            folder.length() + 1, path.length() - ".json".length()));
                    try (Reader reader = resource.openAsReader()) {
                        files.put(id, JsonParser.parseReader(reader));
                    } catch (IOException | JsonParseException e) {
                        broken.accept(id, e.getMessage() + ", from " + resource.sourcePackId());
                    }
                });
        return files;
    }

    /** Understands them. */
    public static <T> Map<ResourceLocation, T> parse(
            Map<ResourceLocation, JsonElement> files,
            Codec<T> codec,
            BiConsumer<ResourceLocation, String> broken) {
        Map<ResourceLocation, T> parsed = new TreeMap<>();
        files.forEach((id, json) ->
                codec.parse(JsonOps.INSTANCE, json)
                        .ifSuccess(value -> parsed.put(id, value))
                        .ifError(error -> broken.accept(id, error.message())));
        return parsed;
    }

    /**
     * Styles with what they take from their {@code parent}: objects are merged field by field, and
     * anything else replaces the parent's. So does a whole picture, whose fields belong together.
     */
    public static Map<ResourceLocation, JsonElement> withParents(
            Map<ResourceLocation, JsonElement> files, BiConsumer<ResourceLocation, String> broken) {
        Map<ResourceLocation, JsonElement> whole = new TreeMap<>();
        files.keySet()
                .forEach(id -> {
                    try {
                        whole.put(id, whole(id, files, new HashSet<>()));
                    } catch (JsonParseException e) {
                        broken.accept(id, e.getMessage());
                    }
                });
        return whole;
    }

    private static JsonObject whole(
            ResourceLocation id,
            Map<ResourceLocation, JsonElement> files,
            Set<ResourceLocation> seen) {
        if (!seen.add(id)) {
            throw new JsonParseException("Is its own parent");
        }
        if (!(files.get(id) instanceof JsonObject own)) {
            throw new JsonParseException(
                    files.containsKey(id) ? "Not an object" : "Missing parent " + id);
        }
        if (!own.has("parent")) {
            return own;
        }
        ResourceLocation parent =
                own.get("parent").isJsonPrimitive()
                        ? ResourceLocation.tryParse(own.get("parent").getAsString())
                        : null;
        if (parent == null) {
            throw new JsonParseException("The parent is not an ID");
        }
        JsonObject merged = merge(whole(parent, files, seen), own);
        merged.remove("parent");
        return merged;
    }

    private static JsonObject merge(JsonObject under, JsonObject over) {
        JsonObject merged = under.deepCopy();
        over.entrySet()
                .forEach(entry -> {
                    JsonElement old = merged.get(entry.getKey());
                    merged.add(
                            entry.getKey(),
                            old instanceof JsonObject a
                                            && entry.getValue() instanceof JsonObject b
                                            && !b.has("texture")
                                    ? merge(a, b)
                                    : entry.getValue());
                });
        return merged;
    }

    /** Leaves out what {@code wrong} finds a reason against. */
    public static <T> void drop(
            Map<ResourceLocation, T> files,
            java.util.function.Function<T, String> wrong,
            BiConsumer<ResourceLocation, String> broken) {
        files.entrySet()
                .removeIf(entry -> {
                    String reason = wrong.apply(entry.getValue());
                    if (reason != null) {
                        broken.accept(entry.getKey(), reason);
                    }
                    return reason != null;
                });
    }

    /** What is wrong with a trigger's kind or cards, or null. */
    public static String wrong(
            Trigger trigger, Predicate<ResourceLocation> kind, Predicate<ResourceLocation> card) {
        if (!kind.test(trigger.on())) {
            return "Unknown kind of trigger " + trigger.on();
        }
        return java.util.stream.Stream.concat(
                        trigger.first().stream(), java.util.stream.Stream.of(trigger.card()))
                .flatMap(either -> either.left().stream())
                .filter(card.negate())
                .findFirst()
                .map(id -> "Missing card " + id)
                .orElse(null);
    }

    public static void log(Iterable<Problem> problems) {
        problems.forEach(problem -> LOGGER.error("Left out: {}", problem));
    }
}
