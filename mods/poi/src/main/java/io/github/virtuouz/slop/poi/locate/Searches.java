package io.github.virtuouz.slop.poi.locate;

import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

/**
 * Runs a search beside the server thread: the input is made on the server thread, the search runs
 * on another and gets only that, and the answer comes back on the server thread. An answer is
 * thrown away if it isn't wanted any more, if a newer search has the same key, or if the server
 * stops.
 *
 * <p>With the Slop core this is one of its jobs; without it, {@link OwnThread}.
 */
public interface Searches {
    /** As the core's. */
    interface Cancel {
        boolean cancelled();

        /** Starts something unless cancelled; null then. Nothing starts after a server stops. */
        @Nullable
        <T> T unlessCancelled(Supplier<T> start);
    }

    /**
     * Call on the server thread.
     *
     * @param failed runs on the server thread if the search fails; the error is already logged
     * @return false if it was not taken, as too many are waiting
     */
    <I extends Record, O> boolean search(
            MinecraftServer server,
            Object key,
            BooleanSupplier wanted,
            Supplier<I> copy,
            BiFunction<I, Cancel, O> search,
            Consumer<O> answer,
            Runnable failed);

    /** The one for this game. */
    static Searches create() {
        // Asked for the class, not the mod: an older core has no jobs. The one that needs it is
        // only
        // loaded if it is there.
        boolean jobs =
                Searches.class
                                .getClassLoader()
                                .getResource("io/github/virtuouz/slop/core/api/jobs/Jobs.class")
                        != null;
        return jobs ? new CoreSearches() : new OwnThread();
    }
}
