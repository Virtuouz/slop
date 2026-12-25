package io.github.virtuouz.slop.mobaffixes.test;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/**
 * Processor time of the server thread, for tests of cost. A limit in milliseconds would hold one
 * machine to another's speed, so such a test compares two of these from the same run.
 */
final class ServerCpu {
    private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();
    private static long started;
    private static long inTicks;

    static {
        ServerTickEvents.START_SERVER_TICK.register(server -> started = now());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (started != 0) {
                inTicks += now() - started;
            }
        });
    }

    private ServerCpu() {}

    /** Of the thread that asks, in nanoseconds. */
    static long now() {
        return THREADS.getCurrentThreadCpuTime();
    }

    /**
     * Nanoseconds spent in all the whole server ticks that are over. Two calls in ticks some way
     * apart differ by what the ticks between them took. Counts from the first call on.
     */
    static long inTicks() {
        return inTicks;
    }
}
