package io.github.virtuouz.slop.core.api.combat;

import org.jetbrains.annotations.Nullable;

/**
 * Which blow the hit that is being done right now belongs to. A blade may take several ticks to
 * pass through a crowd, and two blades may strike in one tick, so the time doesn't say which hits
 * belong together. Whatever counts hits on one enemy asks here. Only on the server's thread.
 */
public final class OneBlow {
    @Nullable private static Object blow;

    private OneBlow() {}

    /** Equal for all hits of one blow, or null if the engine doesn't say: then the tick decides. */
    @Nullable
    public static Object now() {
        return blow;
    }

    /** For the combat engine: does a hit of this blow. */
    public static void during(Object of, Runnable hit) {
        Object before = blow;
        blow = of;
        try {
            hit.run();
        } finally {
            blow = before;
        }
    }
}
