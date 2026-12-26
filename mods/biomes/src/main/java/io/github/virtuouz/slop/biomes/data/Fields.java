package io.github.virtuouz.slop.biomes.data;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What the file formats share: mistakes name their field, and a misspelled field is one. */
public final class Fields {
    /**
     * {@code namespace:path}, always with the namespace: files change each other's entries by their
     * id, so one thing can't have two spellings.
     */
    public static final Codec<String> ID = Codec.STRING.comapFlatMap(Fields::id, id -> id);

    static final Codec<Integer> COLOR =
            Codec.STRING.comapFlatMap(Fields::color, color -> String.format("#%06x", color));

    private Fields() {}

    private static DataResult<String> id(String text) {
        return text.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                ? DataResult.success(text)
                : DataResult.error(
                        () -> "not an id with its namespace, such as minecraft:sand: " + text);
    }

    private static DataResult<Integer> color(String text) {
        return text.matches("#[0-9a-fA-F]{6}")
                ? DataResult.success(Integer.parseInt(text.substring(1), 16))
                : DataResult.error(() -> "not a color, such as #a1b2c3: " + text);
    }

    /** One of these, by its name in small letters. */
    static <E extends Enum<E>> Codec<E> oneOf(E[] values) {
        List<String> names =
                Arrays.stream(values).map(value -> value.name().toLowerCase(Locale.ROOT)).toList();
        return Codec.STRING.comapFlatMap(
                name ->
                        names.contains(name)
                                ? DataResult.success(values[names.indexOf(name)])
                                : DataResult.error(() ->
                                        "not one of " + String.join(", ", names) + ": " + name),
                value -> names.get(value.ordinal()));
    }

    static <A> MapCodec<Optional<A>> optional(Codec<A> codec, String name) {
        return named(codec, name).optionalFieldOf(name);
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
    static <A> Codec<A> strict(MapCodec<A> fields) {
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
