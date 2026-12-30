package io.github.virtuouz.slop.core.api.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class CombatEventsTest {
    @Test
    void lazySynchronousAndIsolated() throws Exception {
        AtomicInteger built = new AtomicInteger();
        Supplier<Observation> make =
                () -> {
                    built.incrementAndGet();
                    UUID zero = new UUID(0, 0);
                    var visit = new Observation.Visit(new Observation.Actor(zero, 1), 1, 1, 1);
                    return new Observation(
                            new Observation.Id(
                                    visit, "", Optional.empty(), Optional.empty(), "end", 1),
                            new Observation.Sample(
                                    zero, "server", zero, 1, -1, -1, 1, "v1", 1, 1, 1, 1),
                            "",
                            new Observation.Marker());
                };
        CombatEvents.emit(make);
        assertEquals(0, built.get());
        List<Thread> calls = new ArrayList<>();
        AutoCloseable broken =
                CombatEvents.observe(value -> {
                    throw new IllegalStateException();
                });
        var take = CombatEvents.take();
        AutoCloseable working = CombatEvents.observe(value -> calls.add(Thread.currentThread()));
        try {
            assertTrue(CombatEvents.observing());
            assertEquals(take, CombatEvents.take());
            CombatEvents.emit(make);
            assertEquals(List.of(Thread.currentThread()), calls);
        } finally {
            working.close();
            broken.close();
        }
        CombatEvents.emit(make);
        assertEquals(1, built.get());
        assertFalse(CombatEvents.observing());
        var next = CombatEvents.observe(value -> {});
        try {
            assertNotEquals(take, CombatEvents.take());
        } finally {
            next.close();
        }
    }
}
