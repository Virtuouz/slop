package io.github.virtuouz.slop.core.api.jobs;

import io.github.virtuouz.slop.core.impl.jobs.CaptureCheck;
import io.github.virtuouz.slop.core.impl.jobs.JobScheduler;
import io.github.virtuouz.slop.core.impl.jobs.ServerJobs;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

/**
 * Heavy calculation off the server thread, in three steps: <em>copy</em> what is needed on the
 * server thread, <em>calculate</em> on a thread of the core's own without touching the world, and
 * <em>apply</em> the result on the server thread.
 *
 * <pre>{@code
 * Jobs.job(MOD_ID, "paths")
 *         .key(mob.getUUID())
 *         .wanted(Wanted.alive(mob))
 *         .copy(() -> new Around(mob.blockPosition(), solidBlocks(mob)))
 *         .calculate((around, cancel) -> route(around))
 *         .apply(route -> follow(mob, route))
 *         .submit(server);
 * }</pre>
 *
 * <ul>
 *   <li>A result is dropped, and never applied, if a newer job with the same mod, name and key was
 *       submitted, if {@link Builder#wanted} says no, or if the server stops. Both are asked every
 *       tick, so a job may be dropped before it has even run.
 *   <li>Results of one mod and name are applied in the order the jobs were submitted, whichever is
 *       calculated first. A dropped or failed one doesn't hold the others back. In which tick they
 *       arrive depends on the machine.
 *   <li>There are one or two threads, so a long calculation delays the others. Mods take turns.
 *   <li>An error in any step is logged with the mod and the name, and ends only that job.
 * </ul>
 *
 * <p>In a development environment, a level, chunk, entity, block entity, server or command source
 * is refused with an {@code IllegalArgumentException}: among what the calculate lambda captured by
 * {@code apply}, and in the snapshot and records inside it by {@code submit}. It can't see into anything else: not into collections, arrays or other objects,
 * not through a captured {@code this}, and not what static methods reach. It isn't checked on a
 * player's server.
 */
public final class Jobs {
    private Jobs() {}

    /** A job of this mod; the name is for {@code /slop perf} and the log. */
    public static Builder job(String mod, String name) {
        return new Builder(mod, name);
    }

    public static final class Builder {
        private final String mod;
        private final String name;
        @Nullable private Object key;
        private BooleanSupplier wanted = () -> true;
        private Runnable failed = () -> {};

        private Builder(String mod, String name) {
            this.mod = mod;
            this.name = name;
        }

        /** A later job with an equal key replaces this one. */
        public Builder key(Object key) {
            this.key = key;
            return this;
        }

        /** Asked on the server thread, each tick and before applying. */
        public Builder wanted(BooleanSupplier wanted) {
            this.wanted = wanted;
            return this;
        }

        /** Runs on the server thread if the job fails, to tell whoever is waiting. */
        public Builder failed(Runnable failed) {
            this.failed = failed;
            return this;
        }

        /** Runs on the server thread, during {@code submit}. */
        public <I extends Snapshot> Copy<I> copy(Supplier<I> copy) {
            return new Copy<>(this, copy);
        }
    }

    public static final class Copy<I extends Snapshot> {
        private final Builder job;
        private final Supplier<I> copy;

        private Copy(Builder job, Supplier<I> copy) {
            this.job = job;
            this.copy = copy;
        }

        /**
         * Runs on another thread. It gets the copy and nothing else, and has to give the same
         * answer for the same copy.
         */
        public <O> Calculation<I, O> calculate(BiFunction<? super I, Cancel, O> calculate) {
            return new Calculation<>(job, copy, calculate);
        }
    }

    public static final class Calculation<I extends Snapshot, O> {
        private final Builder job;
        private final Supplier<I> copy;
        private final BiFunction<? super I, Cancel, O> calculate;

        private Calculation(
                Builder job, Supplier<I> copy, BiFunction<? super I, Cancel, O> calculate) {
            this.job = job;
            this.copy = copy;
            this.calculate = calculate;
        }

        /** Runs on the server thread, at the end of a tick. */
        public Ready apply(Consumer<? super O> apply) {
            CaptureCheck.inDevelopment(calculate, "the calculate step of " + job.name);
            Supplier<I> checked =
                    () -> {
                        I input = copy.get();
                        CaptureCheck.inDevelopment(input, "the snapshot of " + job.name);
                        return input;
                    };
            return new Ready(
                    JobScheduler.Spec.of(
                            job.mod,
                            job.name,
                            job.key,
                            job.wanted,
                            checked,
                            calculate,
                            apply,
                            job.failed));
        }
    }

    public static final class Ready {
        private final JobScheduler.Spec<?, ?> spec;

        private Ready(JobScheduler.Spec<?, ?> spec) {
            this.spec = spec;
        }

        /**
         * Call on the server thread.
         *
         * @return false if the job was not taken: too many are waiting, it isn't wanted, the copy
         *     failed or the server is stopping
         */
        public boolean submit(MinecraftServer server) {
            return ServerJobs.submit(server, spec);
        }
    }
}
