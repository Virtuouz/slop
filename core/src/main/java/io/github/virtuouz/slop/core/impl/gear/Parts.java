package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.perf.Perf;

/** The core's work on gear, for {@code /slop perf}. */
final class Parts {
    static final Perf.Part EFFECTS = Perf.part(SlopCore.MOD_ID, "gear effects");
    static final Perf.Part GEMS = Perf.part(SlopCore.MOD_ID, "gear gems");

    private Parts() {}
}
