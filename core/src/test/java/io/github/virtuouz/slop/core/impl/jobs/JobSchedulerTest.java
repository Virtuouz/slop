package io.github.virtuouz.slop.core.impl.jobs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import io.github.virtuouz.slop.core.api.jobs.Cancel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;

/**
 * The test thread is the server thread and ticks by hand. Where jobs have to overlap, latches make
 * them; no test depends on how fast the machine is. A scheduler without threads keeps every job
 * waiting.
 */
class JobSchedulerTest {
    private final List<String> applied = new ArrayList<>();
    private final AtomicInteger failures = new AtomicInteger();

    private boolean submit(
            JobScheduler jobs,
            String mod,
            Object key,
            BooleanSupplier wanted,
            BiFunction<Object, Cancel, String> calculate) {
        return jobs.submit(
                JobScheduler.Spec.of(
                        mod,
                        "test",
                        key,
                        wanted,
                        () -> "in",
                        calculate,
                        applied::add,
                        failures::incrementAndGet));
    }

    private boolean submit(JobScheduler jobs, String result) {
        return submit(jobs, "a", null, () -> true, (in, cancel) -> result);
    }

    private static void await(CountDownLatch latch) {
        try {
            // Only so that a broken test ends.
            assertTrue(latch.await(60, TimeUnit.SECONDS), "never happened");
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    /** Ticks until nothing is waiting or running, and once more to apply it. */
    private static void drain(JobScheduler jobs) {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (jobs.counts().values().stream().anyMatch(c -> c.waiting() + c.running() > 0)) {
            if (System.nanoTime() > end) {
                fail("jobs never finished");
            }
            jobs.tick();
            Thread.onSpinWait();
        }
        jobs.tick();
    }

    private static JobScheduler.Counts counts(JobScheduler jobs, String mod) {
        return jobs.counts().get(mod + "/test");
    }

    @Test
    void appliesInTheOrderSubmittedWhateverFinishesFirst() {
        try (JobScheduler jobs = new JobScheduler(2, 10, 10)) {
            CountDownLatch second = new CountDownLatch(1);
            submit(
                    jobs,
                    "a",
                    null,
                    () -> true,
                    (in, cancel) -> {
                        await(second);
                        return "first";
                    });
            submit(
                    jobs,
                    "a",
                    null,
                    () -> true,
                    (in, cancel) -> {
                        second.countDown();
                        return "second";
                    });
            drain(jobs);
            assertEquals(List.of("first", "second"), applied);
        }
    }

    @Test
    void anotherNameIsNotHeldBack() {
        try (JobScheduler jobs = new JobScheduler(2, 10, 10)) {
            CountDownLatch hold = new CountDownLatch(1);
            submit(
                    jobs,
                    "a",
                    null,
                    () -> true,
                    (in, cancel) -> {
                        await(hold);
                        return "slow";
                    });
            submit(jobs, "b", null, () -> true, (in, cancel) -> "quick");
            while (applied.isEmpty()) {
                jobs.tick();
                Thread.onSpinWait();
            }
            assertEquals(List.of("quick"), applied);
            hold.countDown();
            drain(jobs);
        }
    }

    @Test
    void aNewerJobWithTheKeyReplacesTheOlderOneEvenWhileItRuns() {
        try (JobScheduler jobs = new JobScheduler(2, 10, 10)) {
            CountDownLatch running = new CountDownLatch(1);
            CountDownLatch hold = new CountDownLatch(1);
            AtomicBoolean told = new AtomicBoolean();
            submit(
                    jobs,
                    "a",
                    "key",
                    () -> true,
                    (in, cancel) -> {
                        running.countDown();
                        await(hold);
                        told.set(cancel.cancelled());
                        return "old";
                    });
            await(running);
            submit(jobs, "a", "key", () -> true, (in, cancel) -> "new");
            // The old one is still running, and doesn't hold the new one back.
            while (applied.isEmpty()) {
                jobs.tick();
                Thread.onSpinWait();
            }
            hold.countDown();
            drain(jobs);
            assertEquals(List.of("new"), applied);
            assertTrue(told.get());
            assertEquals(1, counts(jobs, "a").dropped());
        }
    }

    @Test
    void anUnwantedJobIsDroppedWaitingOrFinished() {
        AtomicBoolean wanted = new AtomicBoolean(true);
        try (JobScheduler jobs = new JobScheduler(0, 10, 10)) {
            submit(jobs, "a", null, wanted::get, (in, cancel) -> "waiting");
            wanted.set(false);
            jobs.tick();
            assertEquals(0, counts(jobs, "a").waiting());
            assertEquals(1, counts(jobs, "a").dropped());
            assertFalse(submit(jobs, "a", null, wanted::get, (in, cancel) -> "never"));
        }
        wanted.set(true);
        try (JobScheduler jobs = new JobScheduler(1, 10, 10)) {
            CountDownLatch done = new CountDownLatch(1);
            submit(
                    jobs,
                    "a",
                    null,
                    wanted::get,
                    (in, cancel) -> {
                        done.countDown();
                        return "finished";
                    });
            submit(jobs, "after");
            await(done);
            wanted.set(false);
            drain(jobs);
            assertEquals(List.of("after"), applied);
        }
    }

    @Test
    void anErrorInAnyStepEndsOnlyThatJob() {
        try (JobScheduler jobs = new JobScheduler(1, 10, 10)) {
            assertFalse(
                    jobs.submit(
                            JobScheduler.Spec.of(
                                    "a",
                                    "test",
                                    null,
                                    () -> true,
                                    () -> {
                                        throw new IllegalStateException("copy");
                                    },
                                    (in, cancel) -> "no",
                                    applied::add,
                                    failures::incrementAndGet)));
            submit(
                    jobs,
                    "a",
                    null,
                    () -> true,
                    (in, cancel) -> {
                        throw new AssertionError("calculate");
                    });
            jobs.submit(
                    JobScheduler.Spec.of(
                            "a",
                            "test",
                            null,
                            () -> true,
                            () -> "in",
                            (in, cancel) -> "apply",
                            out -> {
                                throw new IllegalStateException("apply");
                            },
                            failures::incrementAndGet));
            AtomicInteger asked = new AtomicInteger();
            submit(
                    jobs,
                    "a",
                    null,
                    () -> {
                        if (asked.incrementAndGet() > 1) {
                            throw new IllegalStateException("wanted");
                        }
                        return true;
                    },
                    (in, cancel) -> "no");
            submit(jobs, "fine");
            drain(jobs);
            assertEquals(List.of("fine"), applied);
            assertEquals(4, failures.get());
            assertEquals(4, counts(jobs, "a").failed());
            assertEquals(0, counts(jobs, "a").dropped());
        }
    }

    @Test
    void aFullQueueRefusesButAReplacementStillFits() {
        try (JobScheduler jobs = new JobScheduler(0, 3, 2)) {
            assertTrue(submit(jobs, "a", "one", () -> true, (in, cancel) -> "1"));
            assertTrue(submit(jobs, "a", "two", () -> true, (in, cancel) -> "2"));
            assertFalse(submit(jobs, "a mod's third"));
            assertTrue(submit(jobs, "a", "two", () -> true, (in, cancel) -> "2 again"));
            assertTrue(submit(jobs, "b", null, () -> true, (in, cancel) -> "3"));
            assertFalse(submit(jobs, "c", null, () -> true, (in, cancel) -> "4"));
            assertEquals(2, counts(jobs, "a").waiting());
            assertEquals(1, counts(jobs, "a").refused());
            assertEquals(1, counts(jobs, "c").refused());
        }
    }

    @Test
    void modsTakeTurns() {
        try (JobScheduler jobs = new JobScheduler(1, 10, 10)) {
            CountDownLatch running = new CountDownLatch(1);
            CountDownLatch hold = new CountDownLatch(1);
            List<String> calculated = Collections.synchronizedList(new ArrayList<>());
            submit(
                    jobs,
                    "x",
                    null,
                    () -> true,
                    (in, cancel) -> {
                        running.countDown();
                        await(hold);
                        return "x";
                    });
            await(running);
            for (String job : List.of("a1", "a2", "a3", "b1", "b2")) {
                submit(
                        jobs,
                        job.substring(0, 1),
                        null,
                        () -> true,
                        (in, cancel) -> {
                            calculated.add(job);
                            return job;
                        });
            }
            hold.countDown();
            drain(jobs);
            assertEquals(List.of("a1", "b1", "a2", "b2", "a3"), calculated);
        }
    }

    @Test
    void thousandsOfJobsComeOutTheSameOnOneThreadAndMany() {
        List<String> one = thousands(1);
        List<String> many = thousands(8);
        assertEquals(5000, one.size());
        assertEquals(one, many);
    }

    private List<String> thousands(int threads) {
        applied.clear();
        try (JobScheduler jobs = new JobScheduler(threads, 10_000, 10_000)) {
            for (int i = 0; i < 5000; i++) {
                int number = i;
                submit(jobs, "a", null, () -> true, (in, cancel) -> "job " + number * number);
                if (i % 700 == 0) {
                    jobs.tick();
                }
            }
            drain(jobs);
            assertEquals(5000, counts(jobs, "a").done());
        }
        return List.copyOf(applied);
    }

    @Test
    void stoppingDoesNotWaitAndAppliesNothing() {
        JobScheduler jobs = new JobScheduler(1, 10, 10);
        CountDownLatch running = new CountDownLatch(1);
        CountDownLatch hold = new CountDownLatch(1);
        CountDownLatch over = new CountDownLatch(1);
        AtomicReference<Object> started = new AtomicReference<>("not asked");
        submit(
                jobs,
                "a",
                null,
                () -> true,
                (in, cancel) -> {
                    running.countDown();
                    await(hold);
                    started.set(cancel.unlessCancelled(() -> "started"));
                    over.countDown();
                    throw new IllegalStateException("after the stop");
                });
        submit(jobs, "waiting");
        await(running);
        // Returns although the calculation is held.
        jobs.close();
        assertFalse(submit(jobs, "too late"));
        hold.countDown();
        await(over);
        jobs.tick();
        assertNull(started.get());
        assertEquals(List.of(), applied);
        assertEquals(0, failures.get());
        assertEquals(2, counts(jobs, "a").dropped());
    }

    @Test
    void aSmallMachineHasOneThread() {
        assertEquals(1, JobScheduler.threadsFor(1));
        assertEquals(1, JobScheduler.threadsFor(4));
        assertEquals(2, JobScheduler.threadsFor(8));
        assertEquals(2, JobScheduler.threadsFor(64));
    }
}
