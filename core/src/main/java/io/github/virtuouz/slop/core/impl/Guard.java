package io.github.virtuouz.slop.core.impl;

import io.github.virtuouz.slop.core.SlopCore;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Runs another mod's code. One broken listener mustn't end a tick or keep the others from running,
 * and it's logged only once because combat calls can fail many times a second.
 */
public final class Guard {
    private static final Set<Object> LOGGED = ConcurrentHashMap.newKeySet();

    private Guard() {}

    public static void run(Object listener, Runnable call) {
        get(
                listener,
                () -> {
                    call.run();
                    return null;
                },
                null);
    }

    public static <T> T get(Object listener, Supplier<T> call, T fallback) {
        try {
            return call.get();
        } catch (RuntimeException | LinkageError e) {
            // A LinkageError is what a mod built against another version throws.
            if (LOGGED.add(listener)) {
                SlopCore.LOGGER.error(
                        "{} failed. Further errors from it are not logged.",
                        listener.getClass().getName(),
                        e);
            }
            return fallback;
        }
    }
}
