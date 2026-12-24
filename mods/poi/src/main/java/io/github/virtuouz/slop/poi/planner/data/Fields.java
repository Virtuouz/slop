package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What the file formats share: mistakes name their field, and a misspelled field is one. */
public final class Fields {
    /** {@code namespace:path}. Without a namespace it is {@code minecraft}, as everywhere. */
    public static final Codec<String> ID = Codec.STRING.comapFlatMap(Fields::id, id -> id);

    private Fields() {}

    private static DataResult<String> id(String text) {
        String full = text.indexOf(':') < 0 ? "minecraft:" + text : text;
        return full.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                ? DataResult.success(full)
                : DataResult.error(() -> "not an id: " + text);
    }

    /** A field that has to be there. */
    static <A> MapCodec<A> required(Codec<A> codec, String name) {
        return named(codec, name).fieldOf(name);
    }

    static <A> MapCodec<A> optional(Codec<A> codec, String name, A fallback) {
        return named(codec, name).optionalFieldOf(name, fallback);
    }

    private static <A> Codec<A> named(Codec<A> codec, String name) {
        return new Codec<>() {
            @Override
            public <T> DataResult<Pair<A, T>> decode(DynamicOps<T> ops, T input) {
                return codec.decode(ops, input).mapError(error -> name + ": " + error);
            }

            @Override
            public <T> DataResult<T> encode(A value, DynamicOps<T> ops, T prefix) {
                return codec.encode(value, ops, prefix);
            }
        };
    }

    /** An object with these fields and no others. */
    public static <A> Codec<A> strict(MapCodec<A> fields) {
        Codec<A> codec = fields.codec();
        return new Codec<>() {
            @Override
            public <T> DataResult<Pair<A, T>> decode(DynamicOps<T> ops, T input) {
                Set<String> known = strings(ops, fields.keys(ops)).collect(Collectors.toSet());
                List<String> unknown =
                        ops.getMap(input).result().stream()
                                .flatMap(map -> strings(ops, map.entries().map(Pair::getFirst)))
                                .filter(key -> !known.contains(key))
                                .sorted()
                                .toList();
                return unknown.isEmpty()
                        ? codec.decode(ops, input)
                        : DataResult.error(() -> "unknown field: " + String.join(", ", unknown));
            }

            @Override
            public <T> DataResult<T> encode(A value, DynamicOps<T> ops, T prefix) {
                return codec.encode(value, ops, prefix);
            }
        };
    }

    private static <T> Stream<String> strings(DynamicOps<T> ops, Stream<T> values) {
        return values.flatMap(value -> ops.getStringValue(value).result().stream());
    }
}
