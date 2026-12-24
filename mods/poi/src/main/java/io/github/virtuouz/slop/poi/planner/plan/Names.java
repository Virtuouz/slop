package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.Locale;

/** Writes an enum's constants in lower case. */
final class Names {
    private Names() {}

    static <E extends Enum<E>> Codec<E> of(Class<E> type) {
        return Codec.STRING.comapFlatMap(
                name -> {
                    for (E value : type.getEnumConstants()) {
                        if (value.name().toLowerCase(Locale.ROOT).equals(name)) {
                            return DataResult.success(value);
                        }
                    }
                    return DataResult.error(() -> "unknown: " + name);
                },
                value -> value.name().toLowerCase(Locale.ROOT));
    }
}
