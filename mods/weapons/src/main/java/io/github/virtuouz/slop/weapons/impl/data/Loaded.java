package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import java.util.Map;
import java.util.Optional;

/**
 * A registry entry that may have failed to read. Minecraft refuses to load a world when a registry
 * entry is wrong, so a broken file becomes an empty entry that is reported and then ignored.
 */
public record Loaded<T>(Optional<T> value, String error) {
    public static <T> Codec<Loaded<T>> codec(Codec<T> codec) {
        return new Codec<>() {
            @Override
            public <D> DataResult<Pair<Loaded<T>, D>> decode(DynamicOps<D> ops, D input) {
                DataResult<T> result = codec.parse(ops, input);
                Loaded<T> loaded =
                        result.error()
                                .map(e -> new Loaded<>(Optional.<T>empty(), e.message()))
                                .orElseGet(() -> new Loaded<>(result.result(), ""));
                return DataResult.success(Pair.of(loaded, input));
            }

            @Override
            public <D> DataResult<D> encode(Loaded<T> loaded, DynamicOps<D> ops, D prefix) {
                // A broken entry travels as an empty one, which the player's game can't read
                // either.
                return loaded.value()
                        .map(value -> codec.encode(value, ops, prefix))
                        .orElseGet(() -> DataResult.success(ops.createMap(Map.of())));
            }
        };
    }
}
