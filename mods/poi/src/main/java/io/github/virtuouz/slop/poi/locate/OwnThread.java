package io.github.virtuouz.slop.poi.locate;

import io.github.virtuouz.slop.poi.SlopPoi;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

/** Without the Slop core: one quiet thread. */
final class OwnThread implements Searches {
    private static final class Token implements Cancel {
        private volatile boolean cancelled;

        @Override
        public boolean cancelled() {
            return cancelled;
        }

        @Override
        @Nullable
        public synchronized <T> T unlessCancelled(Supplier<T> start) {
            return cancelled ? null : start.get();
        }

        synchronized void cancel() {
            cancelled = true;
        }
    }

    private record Pending(Token token, BooleanSupplier wanted, Runnable deliver, Future done) {}

    @FunctionalInterface
    private interface Future {
        boolean done();
    }

    private final ExecutorService thread =
            Executors.newSingleThreadExecutor(task -> {
                Thread made = new Thread(task, "Slop POI locate");
                made.setDaemon(true);
                made.setPriority(Thread.MIN_PRIORITY + 1);
                return made;
            });

    /** Only used on the server thread. */
    private final Map<Object, Pending> pending = new LinkedHashMap<>();

    OwnThread() {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            pending.values().forEach(search -> search.token().cancel());
            pending.clear();
        });
    }

    @Override
    public <I extends Record, O> boolean search(
            MinecraftServer server,
            Object key,
            BooleanSupplier wanted,
            Supplier<I> copy,
            BiFunction<I, Cancel, O> search,
            Consumer<O> answer,
            Runnable failed) {
        I input = copy.get();
        Token token = new Token();
        CompletableFuture<O> result =
                CompletableFuture.supplyAsync(
                        () -> token.cancelled() ? null : search.apply(input, token), thread);
        Runnable deliver =
                () -> {
                    O found;
                    try {
                        found = result.join();
                    } catch (RuntimeException e) {
                        SlopPoi.LOGGER.error("A search failed", e);
                        failed.run();
                        return;
                    }
                    answer.accept(found);
                };
        Pending old = pending.put(key, new Pending(token, wanted, deliver, result::isDone));
        if (old != null) {
            old.token().cancel();
        }
        return true;
    }

    private void tick() {
        for (Map.Entry<Object, Pending> entry : List.copyOf(pending.entrySet())) {
            Pending search = entry.getValue();
            boolean wanted = search.wanted().getAsBoolean();
            if (!wanted) {
                search.token().cancel();
            }
            // Removed first: an answer may start the next search under the same key.
            if ((!wanted || search.done().done())
                    && pending.remove(entry.getKey(), search)
                    && wanted) {
                search.deliver().run();
            }
        }
    }
}
