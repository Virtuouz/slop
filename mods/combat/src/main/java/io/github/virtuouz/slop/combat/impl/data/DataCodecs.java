package io.github.virtuouz.slop.combat.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Pieces of the data formats, made so that errors name the field. */
public final class DataCodecs {
    private DataCodecs() {}

    /** A number from min to max. Refuses what isn't finite too. */
    public static Codec<Double> number(String field, double min, double max) {
        return named(
                field,
                Codec.DOUBLE.validate(value ->
                        value >= min && value <= max
                                ? DataResult.success(value)
                                : DataResult.error(
                                        () -> "must be " + min + " to " + max + ", got " + value)));
    }

    public static Codec<Integer> impact(int maximum) {
        return number("impact", 0, maximum)
                .comapFlatMap(
                        value ->
                                value == Math.rint(value)
                                        ? DataResult.success(value.intValue())
                                        : DataResult.error(() -> "impact must be a whole number"),
                        Integer::doubleValue);
    }

    /** Puts the field's name in front of the codec's errors. */
    public static <T> Codec<T> named(String field, Codec<T> codec) {
        return codec.mapResult(
                new Codec.ResultFunction<T>() {
                    @Override
                    public <D> DataResult<com.mojang.datafixers.util.Pair<T, D>> apply(
                            DynamicOps<D> ops,
                            D input,
                            DataResult<com.mojang.datafixers.util.Pair<T, D>> result) {
                        return result.mapError(message -> field + ": " + message);
                    }

                    @Override
                    public <D> DataResult<D> coApply(
                            DynamicOps<D> ops, T input, DataResult<D> result) {
                        return result;
                    }
                });
    }

    /**
     * Refuses fields that the codec doesn't know, so that a misspelled optional field doesn't
     * silently become its default. Names with a namespace, such as Fabric's load conditions, pass.
     *
     * @param extra fields that are read outside this codec
     */
    public static <T> MapCodec<T> strict(MapCodec<T> codec, String... extra) {
        List<String> others = Arrays.asList(extra);
        return new MapCodec<T>() {
            @Override
            public <D> Stream<D> keys(DynamicOps<D> ops) {
                return codec.keys(ops);
            }

            @Override
            public <D> DataResult<T> decode(DynamicOps<D> ops, MapLike<D> input) {
                Set<String> known =
                        Stream.concat(
                                        codec.keys(ops)
                                                .map(k -> ops.getStringValue(k).getOrThrow()),
                                        others.stream())
                                .collect(Collectors.toSet());
                List<String> unknown =
                        input.entries()
                                .map(e -> ops.getStringValue(e.getFirst()).result().orElse("?"))
                                .filter(k -> k.indexOf(':') < 0 && !known.contains(k))
                                .toList();
                return unknown.isEmpty()
                        ? codec.decode(ops, input)
                        : DataResult.error(() -> "unknown field " + unknown);
            }

            @Override
            public <D> RecordBuilder<D> encode(
                    T input, DynamicOps<D> ops, RecordBuilder<D> prefix) {
                return codec.encode(input, ops, prefix);
            }
        };
    }
}
