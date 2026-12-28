package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.datafixers.kinds.App;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** Pieces of the formats of {@link Graph} and {@link BladePath}, with errors that say where. */
final class Codecs {
    private Codecs() {}

    /** A name inside a file. */
    static final Codec<String> NAME =
            Codec.STRING.validate(name ->
                    name.matches("[a-z][a-z0-9_]{0,31}")
                            ? DataResult.success(name)
                            : DataResult.error(() ->
                                    "\""
                                            + name
                                            + "\" isn't a name: a-z, 0-9 and _,"
                                            + " at most 32"));

    static MapCodec<Double> tick(String name) {
        return field(name, 0, Graph.LONGEST).fieldOf(name);
    }

    static Codec<Double> field(String name, double min, double max) {
        return DataCodecs.number(name, min, max);
    }

    static Codec<List<Double>> numbers(String what, int size) {
        return Codec.DOUBLE
                .listOf()
                .validate(row ->
                        row.size() == size && row.stream().allMatch(Double::isFinite)
                                ? DataResult.success(row)
                                : DataResult.error(() -> "must be " + what + ", got " + row));
    }

    static <E extends Enum<E>> Codec<E> named(E[] values) {
        return Codec.STRING.comapFlatMap(
                text ->
                        Arrays.stream(values)
                                .filter(value -> name(value).equals(text))
                                .findFirst()
                                .map(DataResult::success)
                                .orElseGet(() ->
                                        DataResult.error(() ->
                                                "must be one of "
                                                        + Arrays.stream(values)
                                                                .map(Codecs::name)
                                                                .toList()
                                                        + ", got \""
                                                        + text
                                                        + "\"")),
                Codecs::name);
    }

    static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    /**
     * A codec that refuses unknown fields and whatever {@code problem} finds.
     *
     * @param problem says what is wrong, or null
     */
    static <T> Codec<T> record(
            Function<RecordCodecBuilder.Instance<T>, ? extends App<RecordCodecBuilder.Mu<T>, T>>
                    fields,
            Function<T, String> problem) {
        return DataCodecs.strict(RecordCodecBuilder.mapCodec(fields))
                .codec()
                .validate(value -> {
                    String wrong = problem.apply(value);
                    return wrong == null
                            ? DataResult.success(value)
                            : DataResult.error(() -> wrong);
                });
    }
}
