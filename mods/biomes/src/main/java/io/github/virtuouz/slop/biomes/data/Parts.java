package io.github.virtuouz.slop.biomes.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Puts parts together from files that build on each other. What a biome names for a part is
 *
 * <ul>
 *   <li>the id of a file,
 *   <li>a list of such, each laid over the ones before it,
 *   <li>or the fields themselves, with {@code base} for the file or files they are laid over.
 * </ul>
 *
 * Objects are laid over each other field by field, so a file can change a single point of another.
 * {@code null} takes something out. That is why the formats have objects with ids as names where a
 * list would do.
 */
public final class Parts {
    private static final String BASE = "base";

    /** By kind and id. */
    private final Map<PartKind<?>, Map<String, JsonElement>> files;

    public Parts(Map<PartKind<?>, Map<String, JsonElement>> files) {
        this.files = files;
    }

    /**
     * @param part as the biome names it
     * @param hints what is odd but no mistake
     * @throws Mistake if it can't be put together
     */
    public JsonObject resolve(PartKind<?> kind, JsonElement part, List<String> hints) {
        return over(new JsonObject(), kind, part, new ArrayDeque<>(), hints);
    }

    private JsonObject over(
            JsonObject under,
            PartKind<?> kind,
            JsonElement part,
            Deque<String> way,
            List<String> hints) {
        if (part.isJsonPrimitive() && part.getAsJsonPrimitive().isString()) {
            String id = part.getAsString();
            if (way.contains(id)) {
                throw new Mistake(
                        "built on itself: "
                                + Stream.concat(
                                                way.reversed().stream()
                                                        .dropWhile(before -> !before.equals(id)),
                                                Stream.of(id))
                                        .collect(Collectors.joining(" > ")));
            }
            JsonElement file = files.getOrDefault(kind, Map.of()).get(id);
            if (file == null) {
                throw new Mistake("there is no usable " + kind.folder() + " file " + id);
            }
            way.push(id);
            JsonObject result = over(under, kind, file, way, hints);
            way.pop();
            return result;
        }
        if (part instanceof JsonArray list) {
            JsonObject result = under;
            for (JsonElement one : list) {
                if (!one.isJsonPrimitive()) {
                    throw new Mistake("a list may only have ids of files");
                }
                result = over(result, kind, one, way, hints);
            }
            return result;
        }
        if (!(part instanceof JsonObject own)) {
            throw new Mistake("neither the id of a file, a list of them nor fields: " + part);
        }
        JsonObject changes = own.deepCopy();
        JsonElement base = changes.remove(BASE);
        if (base != null && base.isJsonObject()) {
            throw new Mistake("base: has to be the id of a file or a list of them");
        }
        return merge(
                base == null ? under : over(under, kind, base, way, hints), changes, "", hints);
    }

    private static JsonObject merge(
            JsonObject under, JsonObject over, String where, List<String> hints) {
        JsonObject result = under.deepCopy();
        over.entrySet()
                .forEach(entry -> {
                    String name = entry.getKey();
                    JsonElement value = entry.getValue();
                    if (value.isJsonNull()) {
                        if (result.remove(name) == null) {
                            hints.add("null takes nothing out, there is no " + where + name);
                        }
                    } else if (value instanceof JsonObject inner) {
                        JsonObject before =
                                result.get(name) instanceof JsonObject object
                                        ? object
                                        : new JsonObject();
                        result.add(name, merge(before, inner, where + name + ".", hints));
                    } else {
                        result.add(name, value.deepCopy());
                    }
                });
        return result;
    }
}
