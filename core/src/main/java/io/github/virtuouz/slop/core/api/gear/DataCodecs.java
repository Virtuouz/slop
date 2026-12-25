package io.github.virtuouz.slop.core.api.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import java.util.Set;

/** Checks whose messages name the field, so a pack's author finds the mistake. */
public final class DataCodecs {
    private DataCodecs() {}

    public static Codec<Double> number(String name, double min, double max) {
        return Codec.DOUBLE.validate(value ->
                value >= min && value <= max
                        ? DataResult.success(value)
                        : DataResult.error(() ->
                                name
                                        + ": must be from "
                                        + min
                                        + " to "
                                        + max
                                        + ", but is "
                                        + value));
    }

    /** Refuses fields the codec doesn't know, so a typo isn't taken for a missing field. */
    public static <T> Codec<T> strict(Codec<T> codec, String... fields) {
        Set<String> known = Set.of(fields);
        return Codec.PASSTHROUGH.flatXmap(
                dynamic -> {
                    var unknown =
                            dynamic.asMapOpt()
                                    .result()
                                    .flatMap(map ->
                                            map.map(pair -> pair.getFirst().asString(""))
                                                    .filter(key -> !known.contains(key))
                                                    .findFirst());
                    return unknown.isPresent()
                            ? DataResult.error(() -> unknown.get() + ": unknown field")
                            : codec.parse(dynamic);
                },
                value ->
                        codec.encodeStart(JsonOps.INSTANCE, value)
                                .map(json -> new Dynamic<>(JsonOps.INSTANCE, json)));
    }
}
