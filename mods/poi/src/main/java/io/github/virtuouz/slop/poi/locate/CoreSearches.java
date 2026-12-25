package io.github.virtuouz.slop.poi.locate;

import io.github.virtuouz.slop.core.api.jobs.Jobs;
import io.github.virtuouz.slop.core.api.jobs.Snapshot;
import io.github.virtuouz.slop.poi.SlopPoi;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

/** Searches as jobs of the Slop core, which {@code /slop perf} shows. */
final class CoreSearches implements Searches {
    private record Copied<I extends Record>(I input) implements Snapshot {}

    @Override
    public <I extends Record, O> boolean search(
            MinecraftServer server,
            Object key,
            BooleanSupplier wanted,
            Supplier<I> copy,
            BiFunction<I, Cancel, O> search,
            Consumer<O> answer,
            Runnable failed) {
        return Jobs.job(SlopPoi.MOD_ID, "locate")
                .key(key)
                .wanted(wanted)
                .failed(failed)
                .copy(() -> new Copied<>(copy.get()))
                .calculate((copied, cancel) -> search.apply(copied.input(), adapt(cancel)))
                .apply(answer)
                .submit(server);
    }

    private static Cancel adapt(io.github.virtuouz.slop.core.api.jobs.Cancel cancel) {
        return new Cancel() {
            @Override
            public boolean cancelled() {
                return cancel.cancelled();
            }

            @Override
            @Nullable
            public <T> T unlessCancelled(Supplier<T> start) {
                return cancel.unlessCancelled(start);
            }
        };
    }
}
