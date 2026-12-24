package io.github.virtuouz.slop.poi.impl;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import java.util.Optional;

/**
 * A registry entry that may have failed to read. Minecraft refuses to load a world when a registry
 * entry is wrong, so a broken file becomes an empty entry that is reported and then ignored.
 */
public record Loaded<T>(Optional<T> value, String error) {
    /** Stands in for a file that isn't JSON at all, with what was wrong with it. */
    private static final String UNREADABLE = "slop_poi:unreadable";

    public static JsonElement unreadable(String why) {
        JsonObject json = new JsonObject();
        json.addProperty(UNREADABLE, why);
        return json;
    }

    public static <T> Codec<Loaded<T>> codec(Codec<T> codec) {
        return new Codec<>() {
            @Override
            public <D> DataResult<Pair<Loaded<T>, D>> decode(DynamicOps<D> ops, D input) {
                JsonElement json = ops.convertTo(JsonOps.INSTANCE, input);
                if (json.isJsonObject() && json.getAsJsonObject().has(UNREADABLE)) {
                    String why = json.getAsJsonObject().get(UNREADABLE).getAsString();
                    return DataResult.success(Pair.of(new Loaded<>(Optional.empty(), why), input));
                }
                DataResult<T> result = codec.parse(ops, input);
                Loaded<T> loaded =
                        result.error()
                                .map(e -> new Loaded<>(Optional.<T>empty(), e.message()))
                                .orElseGet(() -> new Loaded<>(result.result(), ""));
                return DataResult.success(Pair.of(loaded, input));
            }

            @Override
            public <D> DataResult<D> encode(Loaded<T> loaded, DynamicOps<D> ops, D prefix) {
                return loaded.value()
                        .map(value -> codec.encode(value, ops, prefix))
                        .orElseGet(() -> DataResult.error(() -> loaded.error()));
            }
        };
    }
}
