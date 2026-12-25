package io.github.virtuouz.slop.core.impl.perf;

import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.List;
import java.util.Map;

/**
 * One measurement.
 *
 * @param seconds real time since it started
 * @param tickNanos how long each server tick took
 * @param cpuNanos how long the server thread was running in each, which other programs on the
 *     machine change far less
 * @param players on average
 * @param allocatedBytes memory made by all threads
 * @param packetBytes encoded bytes sent to players, by the mod of the message
 */
public record Snapshot(
        double seconds,
        long[] tickNanos,
        long[] cpuNanos,
        double players,
        long allocatedBytes,
        long packets,
        Map<String, Long> packetBytes,
        List<Part> parts) {
    /**
     * @param perTick the part's own time on the server thread in each tick
     * @param otherNanos its time on other threads, such as the ones that make chunks
     */
    public record Part(
            String mod,
            String name,
            long calls,
            long serverNanos,
            long otherNanos,
            long[] perTick,
            long allocatedBytes,
            long[] work) {
        public long work(Perf.Work kind) {
            return work[kind.ordinal()];
        }
    }

    public int ticks() {
        return tickNanos.length;
    }

    /** The part, or one that did nothing. */
    public Part part(String mod, String name) {
        return parts.stream()
                .filter(part -> part.mod().equals(mod) && part.name().equals(name))
                .findFirst()
                .orElseGet(() ->
                        new Part(
                                mod,
                                name,
                                0,
                                0,
                                0,
                                new long[0],
                                0,
                                new long[Perf.Work.values().length]));
    }
}
