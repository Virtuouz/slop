package io.github.virtuouz.slop.core.impl.jobs;

import io.github.virtuouz.slop.core.api.jobs.Cancel;
import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The queue and the threads behind {@link io.github.virtuouz.slop.core.api.jobs.Jobs}. It knows
 * nothing of a server: {@link #submit}, {@link #tick} and {@link #close} are called by the thread
 * that owns it, which is the only one that runs copy, wanted, apply and failed. The lock is this
 * object, and none of a job's own code runs while it is held.
 */
public final class JobScheduler implements AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_core");

    /** One job as it was described. */
    public record Spec<I, O>(
            String mod,
            String name,
            @Nullable Object key,
            BooleanSupplier wanted,
            Supplier<? extends I> copy,
            BiFunction<? super I, Cancel, O> calculate,
            Consumer<? super O> apply,
            Runnable failed) {
        public static <I, O> Spec<I, O> of(
                String mod,
                String name,
                @Nullable Object key,
                BooleanSupplier wanted,
                Supplier<? extends I> copy,
                BiFunction<? super I, Cancel, O> calculate,
                Consumer<? super O> apply,
                Runnable failed) {
            return new Spec<>(mod, name, key, wanted, copy, calculate, apply, failed);
        }
    }

    /** What has become of the jobs of one mod and name. */
    public record Counts(
            int waiting, int running, long done, long dropped, long refused, long failed) {}

    private static final class Kind {
        final Perf.Part perf;

        /** Every job that is neither applied nor dropped, oldest first. */
        final Deque<Job<?, ?>> order = new ArrayDeque<>();

        int running;
        long done;
        long dropped;
        long refused;
        long failed;

        Kind(String mod, String name) {
            perf = Perf.part(mod, "job: " + name);
        }
    }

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

    private static final class Job<I, O> {
        final Spec<I, O> spec;
        final Kind kind;
        final Token token = new Token();
        I input;
        O result;
        @Nullable Throwable error;
        boolean finished;

        /** Counted as failed already, so not as dropped too. Only the owner's thread uses it. */
        boolean reported;

        Job(Spec<I, O> spec, Kind kind) {
            this.spec = spec;
            this.kind = kind;
        }

        void calculate() {
            kind.perf.enter();
            try {
                result = spec.calculate().apply(input, token);
            } finally {
                kind.perf.exit();
            }
        }

        void apply() {
            spec.apply().accept(result);
        }
    }

    private final int mostWaiting;
    private final int mostPerMod;
    private final Map<String, Kind> kinds = new TreeMap<>();

    /** The waiting jobs of each mod that has some; the first mod is next. */
    private final Map<String, Deque<Job<?, ?>>> waiting = new LinkedHashMap<>();

    private final List<Thread> threads = new ArrayList<>();
    private int waitingCount;
    private boolean closed;

    public JobScheduler(int threads, int mostWaiting, int mostPerMod) {
        this.mostWaiting = mostWaiting;
        this.mostPerMod = mostPerMod;
        for (int i = 1; i <= threads; i++) {
            Thread thread = new Thread(this::work, "Slop jobs " + i);
            thread.setDaemon(true);
            thread.setPriority(Thread.MIN_PRIORITY + 1);
            thread.start();
            this.threads.add(thread);
        }
    }

    /** Few, so that the game keeps its cores; one on a small machine. */
    public static int threadsFor(int cores) {
        return Math.clamp(cores / 4, 1, 2);
    }

    public <I, O> boolean submit(Spec<I, O> spec) {
        Kind kind;
        synchronized (this) {
            if (closed) {
                return false;
            }
            kind =
                    kinds.computeIfAbsent(
                            spec.mod() + "/" + spec.name(),
                            unused -> new Kind(spec.mod(), spec.name()));
            // Before the limit is looked at, as the old job makes room for the new one.
            if (spec.key() != null) {
                for (Job<?, ?> old : List.copyOf(kind.order)) {
                    if (Objects.equals(old.spec.key(), spec.key())) {
                        drop(old);
                    }
                }
            }
            Deque<Job<?, ?>> ofMod = waiting.get(spec.mod());
            if (waitingCount >= mostWaiting || (ofMod != null && ofMod.size() >= mostPerMod)) {
                kind.refused++;
                return false;
            }
        }
        Job<I, O> job = new Job<>(spec, kind);
        kind.perf.enter();
        try {
            if (!spec.wanted().getAsBoolean()) {
                synchronized (this) {
                    kind.dropped++;
                }
                return false;
            }
            job.input = spec.copy().get();
        } catch (CaptureCheck.Mistake e) {
            // A mistake in the calling code, such as a level in the snapshot.
            throw e;
        } catch (RuntimeException e) {
            fail(job, "copy", e);
            return false;
        } finally {
            kind.perf.exit();
        }
        synchronized (this) {
            kind.order.add(job);
            waiting.computeIfAbsent(spec.mod(), unused -> new ArrayDeque<>()).add(job);
            waitingCount++;
            notify();
        }
        return true;
    }

    /** Drops what is no longer wanted and applies what is ready. */
    public void tick() {
        List<Job<?, ?>> all = new ArrayList<>();
        List<Kind> now;
        synchronized (this) {
            now = List.copyOf(kinds.values());
            now.forEach(kind -> all.addAll(kind.order));
        }
        for (Job<?, ?> job : all) {
            if (!wanted(job)) {
                synchronized (this) {
                    drop(job);
                }
            }
        }
        for (Kind kind : now) {
            while (applyNext(kind)) {
                // Until the oldest job of this kind is still being calculated.
            }
        }
    }

    private boolean applyNext(Kind kind) {
        Job<?, ?> job;
        synchronized (this) {
            job = kind.order.peek();
            if (job == null || !job.finished) {
                return false;
            }
            kind.order.poll();
        }
        if (job.error != null) {
            fail(job, "calculate", job.error);
            return true;
        }
        // Asked again: an earlier apply of this tick may have changed things.
        if (!wanted(job)) {
            if (!job.reported) {
                synchronized (this) {
                    kind.dropped++;
                }
            }
            return true;
        }
        kind.perf.enter();
        try {
            job.apply();
            synchronized (this) {
                kind.done++;
            }
        } catch (RuntimeException e) {
            fail(job, "apply", e);
        } finally {
            kind.perf.exit();
        }
        return true;
    }

    private boolean wanted(Job<?, ?> job) {
        try {
            return job.spec.wanted().getAsBoolean();
        } catch (RuntimeException e) {
            synchronized (this) {
                remove(job);
            }
            job.reported = true;
            fail(job, "wanted", e);
            return false;
        }
    }

    private void fail(Job<?, ?> job, String step, Throwable error) {
        synchronized (this) {
            job.kind.failed++;
        }
        LOGGER.error("Job {} of {} failed in {}", job.spec.name(), job.spec.mod(), step, error);
        try {
            job.spec.failed().run();
        } catch (RuntimeException e) {
            LOGGER.error("Job {} of {} failed in failed", job.spec.name(), job.spec.mod(), e);
        }
    }

    /** Holding the lock. Does nothing to a job that was already applied or dropped. */
    private void drop(Job<?, ?> job) {
        if (job.kind.order.contains(job)) {
            remove(job);
            job.kind.dropped++;
        }
    }

    private void remove(Job<?, ?> job) {
        job.kind.order.remove(job);
        job.token.cancel();
        Deque<Job<?, ?>> ofMod = waiting.get(job.spec.mod());
        if (ofMod != null && ofMod.remove(job)) {
            waitingCount--;
            if (ofMod.isEmpty()) {
                waiting.remove(job.spec.mod());
            }
        }
    }

    private void work() {
        while (true) {
            Job<?, ?> job;
            synchronized (this) {
                while (!closed && waiting.isEmpty()) {
                    try {
                        wait();
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                if (closed) {
                    return;
                }
                job = take();
                job.kind.running++;
            }
            Throwable error = null;
            try {
                job.calculate();
            } catch (Throwable e) {
                // Reported by the owner's thread, and not at all if nobody wants the job.
                error = e;
            }
            synchronized (this) {
                job.kind.running--;
                job.error = error;
                job.finished = true;
            }
        }
    }

    /** Holding the lock. The first mod's oldest job; that mod goes to the back. */
    private Job<?, ?> take() {
        var next = waiting.entrySet().iterator().next();
        String mod = next.getKey();
        Deque<Job<?, ?>> jobs = next.getValue();
        waiting.remove(mod);
        Job<?, ?> job = jobs.poll();
        if (!jobs.isEmpty()) {
            waiting.put(mod, jobs);
        }
        waitingCount--;
        return job;
    }

    /** By {@code mod/name}. */
    public synchronized Map<String, Counts> counts() {
        Map<String, Counts> counts = new TreeMap<>();
        kinds.forEach((key, kind) -> {
            long queued =
                    waiting.values().stream()
                            .flatMap(Deque::stream)
                            .filter(job -> job.kind == kind)
                            .count();
            counts.put(
                    key,
                    new Counts(
                            (int) queued,
                            kind.running,
                            kind.done,
                            kind.dropped,
                            kind.refused,
                            kind.failed));
        });
        return counts;
    }

    /**
     * Drops everything, so that nothing more is applied. It doesn't wait for the threads, and
     * doesn't interrupt them, which could close a file they share with the game.
     */
    @Override
    public synchronized void close() {
        closed = true;
        for (Kind kind : kinds.values()) {
            for (Job<?, ?> job : List.copyOf(kind.order)) {
                drop(job);
            }
        }
        notifyAll();
    }
}
