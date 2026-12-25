package io.github.virtuouz.slop.poi.impl;

import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Tells the Slop core's {@code /slop perf} what this mod's work costs. This mod doesn't need the
 * core: without it, the work just runs.
 */
public final class Timing {
    private static final String HOOK = "slop_core:perf";

    private Timing() {}

    public static <T> T timed(String part, Supplier<T> work) {
        Object hook = FabricLoader.getInstance().getObjectShare().get(HOOK);
        if (!(hook instanceof BiConsumer<?, ?>)) {
            return work.get();
        }
        @SuppressWarnings("unchecked")
        BiConsumer<String, Boolean> parts = (BiConsumer<String, Boolean>) hook;
        String key = "slop_poi/" + part;
        parts.accept(key, true);
        try {
            return work.get();
        } finally {
            parts.accept(key, false);
        }
    }
}
