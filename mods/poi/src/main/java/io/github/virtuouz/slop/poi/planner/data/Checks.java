package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.List;

final class Checks {
    private Checks() {}

    static DataResult<String> oneOf(String value, List<String> known, String what) {
        return known.contains(value)
                ? DataResult.success(value)
                : DataResult.error(() ->
                        "there is no " + what + " " + value + ", only " + String.join(", ", known));
    }

    /** At least one. */
    static Codec<List<Weighted>> choices() {
        return Weighted.CODEC.listOf(1, Integer.MAX_VALUE);
    }
}
