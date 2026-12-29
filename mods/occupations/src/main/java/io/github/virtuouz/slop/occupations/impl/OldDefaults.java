package io.github.virtuouz.slop.occupations.impl;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/** Keep a server's own limit when lifting the old ceiling. */
final class OldDefaults {
    private OldDefaults() {}

    static void forget(JsonObject file) {
        if (file.get("gear") instanceof JsonObject gear
                && gear.get("best_score") instanceof JsonPrimitive score
                && score.isNumber()
                && score.getAsDouble() == 150) {
            gear.remove("best_score");
        }
    }
}
