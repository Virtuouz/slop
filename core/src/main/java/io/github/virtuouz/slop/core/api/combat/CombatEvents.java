package io.github.virtuouz.slop.core.api.combat;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Optional diagnostics. Observers run on the emitting thread and cannot change the result. */
public final class CombatEvents {
    private static final CopyOnWriteArrayList<Consumer<Observation>> OBSERVERS =
            new CopyOnWriteArrayList<>();

    private static volatile UUID take = new UUID(0, 0);

    /** Check before allocating even a capturing supplier on a hot path. */
    public static boolean observing() {
        return !OBSERVERS.isEmpty();
    }

    /** Overlapping listeners share a take across the integrated server and client. */
    public static UUID take() {
        return take;
    }

    private CombatEvents() {}

    /** Close to unsubscribe. An emission already underway may still reach the observer. */
    public static synchronized AutoCloseable observe(Consumer<Observation> observer) {
        Objects.requireNonNull(observer);
        Consumer<Observation> subscription = observer::accept;
        if (!observing()) take = UUID.randomUUID();
        OBSERVERS.add(subscription);
        return () -> {
            synchronized (CombatEvents.class) {
                OBSERVERS.remove(subscription);
            }
        };
    }

    /** Avoid capturing before/after snapshots while nobody is recording. */
    public static boolean observed() {
        return !OBSERVERS.isEmpty();
    }

    /** Construct the value once, only if someone is listening. */
    public static void emit(Supplier<Observation> event) {
        if (OBSERVERS.isEmpty()) return;
        Observation value = event.get();
        for (Consumer<Observation> observer : OBSERVERS) {
            try {
                observer.accept(value);
            } catch (Exception ignored) {
                // A broken probe must not interrupt combat or silence the next probe.
            }
        }
    }
}
