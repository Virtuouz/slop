package io.github.virtuouz.slop.events;

import com.google.gson.JsonObject;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Catch misspellings before an optional condition silently disappears. */
record Fields(JsonObject json) {
    Fields(JsonObject json, String... keys) {
        this(json);
        var allowed = Set.of(keys);
        for (String key : json.keySet()) {
            if (!allowed.contains(key)) throw new IllegalArgumentException("Unknown field " + key);
        }
    }

    String text(String key) {
        var value = json.get(key);
        if (value != null
                && value.isJsonPrimitive()
                && value.getAsJsonPrimitive().isString()
                && !value.getAsString().isBlank()) return value.getAsString();
        throw new IllegalArgumentException("Expected text for " + key);
    }

    ResourceLocation id(String key) {
        return ResourceLocation.parse(text(key));
    }

    @Nullable
    ResourceLocation optional(String key) {
        return json.has(key) ? id(key) : null;
    }

    boolean flag(String key) {
        var value = json.get(key);
        if (value == null) return false;
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean())
            return value.getAsBoolean();
        throw new IllegalArgumentException("Expected true or false for " + key);
    }

    int number(String key, int min, int max, int fallback) {
        if (!json.has(key) && fallback >= min && fallback <= max) return fallback;
        var value = json.get(key);
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            int n = value.getAsBigDecimal().intValueExact();
            if (n >= min && n <= max) return n;
        }
        throw new IllegalArgumentException("Expected " + key + " in " + min + ".." + max);
    }
}
