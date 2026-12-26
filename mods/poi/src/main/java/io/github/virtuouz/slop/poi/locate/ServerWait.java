package io.github.virtuouz.slop.poi.locate;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Ends the game's own {@code /locate} for one of our places when it takes too long, because the
 * whole server waits for it. Only the thread of that command is limited, never one that makes
 * chunks.
 */
public final class ServerWait {
    /** Thrown out of a search that took too long. */
    public static final class TooLong extends RuntimeException {
        private static final long serialVersionUID = 1L;

        TooLong() {
            super(null, null, false, false);
        }
    }

    /** How long the server may stand still. The spot looked at when it is over is finished. */
    static volatile long limitNanos = TimeUnit.SECONDS.toNanos(5);

    private static final ThreadLocal<Long> UNTIL = new ThreadLocal<>();

    private ServerWait() {}

    /** Runs a search in which {@link #check} throws {@link TooLong} once the time is over. */
    public static <T> T limited(Supplier<T> search) {
        UNTIL.set(System.nanoTime() + limitNanos);
        try {
            return search.get();
        } finally {
            UNTIL.remove();
        }
    }

    /** Called before each spot. Does nothing outside such a search. */
    public static void check() {
        Long until = UNTIL.get();
        if (until != null && System.nanoTime() - until >= 0) {
            throw new TooLong();
        }
    }
}
