package io.github.virtuouz.slop.core.api.jobs;

import java.util.function.Supplier;
import org.jetbrains.annotations.Nullable;

/**
 * Whether anyone still wants the calculation that is running. A long one should ask now and then,
 * and return early (with anything, or by throwing): its result is thrown away either way.
 */
public interface Cancel {
    boolean cancelled();

    /**
     * Runs a short start of something, such as asking for a file to be read, unless the job was
     * cancelled; null if it was. A server that stops cancels on the server thread, and that waits
     * for this: nothing is started afterwards.
     */
    @Nullable
    <T> T unlessCancelled(Supplier<T> start);
}
