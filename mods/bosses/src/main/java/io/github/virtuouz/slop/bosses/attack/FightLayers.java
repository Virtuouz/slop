package io.github.virtuouz.slop.bosses.attack;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * Lays the files for one boss over each other: ours, those of data packs, and the server owner's.
 * Objects are merged, and anything else is replaced. A file with {@code "replace": true} starts
 * from nothing.
 */
public final class FightLayers {
    private static final String REPLACE = "replace";

    private FightLayers() {}

    /**
     * One file.
     *
     * @param json null if it isn't JSON at all, which {@code problem} then describes
     */
    public record Layer(String name, @Nullable JsonElement json, String problem) {
        public Layer(String name, JsonElement json) {
            this(name, json, "");
        }
    }

    /** Where a setting comes from, and what it is there. */
    public record Source(String layer, String value) {}

    /** What all of them make together. No rules if not one of them could be read. */
    public record Stack(@Nullable FightRules rules, List<String> mistakes) {}

    /** Turns the merged file into rules, or throws a {@link JsonParseException}. */
    public interface Reader {
        FightRules read(JsonObject json, Map<String, Source> sources);
    }

    /**
     * Reads them, the lowest first. One with a mistake is left out whole, and the others stay. They
     * are read again with each layer, so that the right one is blamed.
     */
    public static Stack read(Collection<Layer> layers, Reader reader) {
        List<String> mistakes = new ArrayList<>();
        JsonObject below = new JsonObject();
        Map<String, Source> sources = Map.of();
        FightRules rules = null;
        for (Layer layer : layers) {
            try {
                if (layer.json() == null) {
                    throw new JsonParseException(layer.problem());
                }
                if (!layer.json().isJsonObject()) {
                    throw new JsonParseException("must be an object");
                }
                JsonObject over = layer.json().getAsJsonObject().deepCopy();
                boolean replaces = replaces(over);
                JsonObject merged = replaces ? new JsonObject() : below.deepCopy();
                Map<String, Source> from = new HashMap<>(replaces ? Map.of() : sources);
                merge(merged, over);
                note(over, "", layer.name(), from);
                rules = reader.read(merged, Map.copyOf(from));
                below = merged;
                sources = from;
            } catch (JsonParseException mistake) {
                mistakes.add(layer.name() + ": " + mistake.getMessage());
            }
        }
        return new Stack(rules, List.copyOf(mistakes));
    }

    private static boolean replaces(JsonObject layer) {
        JsonElement replace = layer.remove(REPLACE);
        if (replace == null) {
            return false;
        }
        if (!replace.isJsonPrimitive() || !replace.getAsJsonPrimitive().isBoolean()) {
            throw new JsonParseException("replace must be true or false: " + replace);
        }
        return replace.getAsBoolean();
    }

    static void merge(JsonObject into, JsonObject over) {
        for (Map.Entry<String, JsonElement> entry : over.entrySet()) {
            JsonElement below = into.get(entry.getKey());
            if (below != null && below.isJsonObject() && entry.getValue().isJsonObject()) {
                merge(below.getAsJsonObject(), entry.getValue().getAsJsonObject());
            } else {
                into.add(entry.getKey(), entry.getValue().deepCopy());
            }
        }
    }

    private static void note(
            JsonObject layer, String path, String name, Map<String, Source> sources) {
        for (Map.Entry<String, JsonElement> entry : layer.entrySet()) {
            String at = path + entry.getKey();
            if (entry.getValue().isJsonObject()) {
                note(entry.getValue().getAsJsonObject(), at + ".", name, sources);
            } else {
                sources.put(at, new Source(name, entry.getValue().toString()));
            }
        }
    }
}
