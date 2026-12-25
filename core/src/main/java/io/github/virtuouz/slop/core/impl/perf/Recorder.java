package io.github.virtuouz.slop.core.impl.perf;

import io.github.virtuouz.slop.core.api.perf.Perf;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;

/**
 * Collects what the parts report while measuring is on. Times are a part's own: what runs inside
 * another part counts only for the inner one.
 */
public final class Recorder {
    /** The one field every call reads while measuring is off. */
    public static volatile boolean on;

    /** About an hour. Later ticks only add to the totals. */
    private static final int MOST_TICKS = 72_000;

    private static final Map<String, Perf.Part> PARTS = new ConcurrentHashMap<>();
    private static final Perf.Part OUTSIDE = Perf.part("other", "outside any part");
    private static final com.sun.management.ThreadMXBean THREADS =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final ThreadLocal<Stack> STACK = ThreadLocal.withInitial(Stack::new);

    private static volatile Session session;

    private Recorder() {}

    public static Perf.Part part(String key, Supplier<Perf.Part> make) {
        return PARTS.computeIfAbsent(key, unused -> make.get());
    }

    public static void register() {
        ServerTickEvents.START_SERVER_TICK.register(server -> startTick());
        ServerTickEvents.END_SERVER_TICK.register(Recorder::endTick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> stop());
    }

    /** What one part did. */
    private static final class Stats {
        final LongAdder calls = new LongAdder();
        final LongAdder serverNanos = new LongAdder();
        final LongAdder otherNanos = new LongAdder();
        final LongAdder bytes = new LongAdder();
        final LongAdder[] work = new LongAdder[Perf.Work.values().length];
        final LongAdder thisTick = new LongAdder();
        long[] ticks = new long[0];

        Stats() {
            Arrays.setAll(work, i -> new LongAdder());
        }
    }

    private static final class Session {
        final Thread server;
        final Map<Perf.Part, Stats> parts = new ConcurrentHashMap<>();
        final Map<String, LongAdder> packetBytes = new ConcurrentHashMap<>();
        final LongAdder packets = new LongAdder();
        final long startedAt = System.nanoTime();
        final long[] allocatedAtStart;
        final long[] threadsAtStart;
        long[] wall = new long[1024];
        long[] cpu = new long[1024];
        int ticks;
        long playerTicks;
        int entitiesMost;
        long tickStart;
        long tickCpuStart;

        Session(Thread server) {
            this.server = server;
            threadsAtStart = THREADS.getAllThreadIds();
            allocatedAtStart = THREADS.getThreadAllocatedBytes(threadsAtStart);
        }

        Stats stats(Perf.Part part) {
            Stats stats = parts.get(part);
            return stats != null ? stats : parts.computeIfAbsent(part, unused -> new Stats());
        }
    }

    private static final class Frame {
        Perf.Part part;
        long nanos;
        long innerNanos;
        long bytes;
        long innerBytes;
    }

    private static final class Stack {
        final List<Frame> frames = new ArrayList<>();
        int depth;
        Session session;
    }

    /** Starts from nothing. */
    public static void start(MinecraftServer server) {
        session = new Session(server.getRunningThread());
        on = true;
    }

    public static void stop() {
        on = false;
    }

    private static Stack stack() {
        Stack stack = STACK.get();
        // Left over from a part that was open when an earlier measurement ended.
        if (stack.session != session) {
            stack.session = session;
            stack.depth = 0;
        }
        return stack;
    }

    public static void enter(Perf.Part part) {
        Stack stack = stack();
        if (stack.depth == stack.frames.size()) {
            stack.frames.add(new Frame());
        }
        Frame frame = stack.frames.get(stack.depth++);
        frame.part = part;
        frame.innerNanos = 0;
        frame.innerBytes = 0;
        frame.bytes = THREADS.getCurrentThreadAllocatedBytes();
        frame.nanos = System.nanoTime();
    }

    public static void exit(Perf.Part part) {
        long nanos = System.nanoTime();
        long bytes = THREADS.getCurrentThreadAllocatedBytes();
        Stack stack = stack();
        Session now = stack.session;
        // Measuring was switched on inside this part.
        if (now == null || stack.depth == 0 || stack.frames.get(stack.depth - 1).part != part) {
            return;
        }
        Frame frame = stack.frames.get(--stack.depth);
        long took = nanos - frame.nanos;
        long made = bytes - frame.bytes;
        if (stack.depth > 0) {
            Frame outer = stack.frames.get(stack.depth - 1);
            outer.innerNanos += took;
            outer.innerBytes += made;
        }
        Stats stats = now.stats(part);
        stats.calls.increment();
        stats.bytes.add(made - frame.innerBytes);
        if (Thread.currentThread() == now.server) {
            stats.serverNanos.add(took - frame.innerNanos);
            stats.thisTick.add(took - frame.innerNanos);
        } else {
            stats.otherNanos.add(took - frame.innerNanos);
        }
    }

    public static void count(Perf.Part part, Perf.Work work, long amount) {
        Session now = session;
        if (now != null) {
            now.stats(part).work[work.ordinal()].add(amount);
        }
    }

    /** Counts for the part that is running on this thread. */
    public static void count(Perf.Work work, long amount) {
        Stack stack = stack();
        count(stack.depth > 0 ? stack.frames.get(stack.depth - 1).part : OUTSIDE, work, amount);
    }

    /** A packet to a player was encoded. */
    public static void sent(String mod, int bytes) {
        Session now = session;
        if (now != null) {
            now.packets.increment();
            now.packetBytes.computeIfAbsent(mod, unused -> new LongAdder()).add(bytes);
        }
    }

    private static void startTick() {
        Session now = session;
        if (on && now != null) {
            now.tickCpuStart = THREADS.getCurrentThreadCpuTime();
            now.tickStart = System.nanoTime();
        }
    }

    private static void endTick(MinecraftServer server) {
        Session now = session;
        // The tick in which measuring was switched on has no start.
        if (!on || now == null || now.tickStart == 0 || now.ticks >= MOST_TICKS) {
            return;
        }
        int tick = now.ticks++;
        if (tick == now.wall.length) {
            now.wall = Arrays.copyOf(now.wall, tick * 2);
            now.cpu = Arrays.copyOf(now.cpu, tick * 2);
        }
        now.wall[tick] = System.nanoTime() - now.tickStart;
        now.cpu[tick] = THREADS.getCurrentThreadCpuTime() - now.tickCpuStart;
        now.playerTicks += server.getPlayerCount();
        for (Stats stats : now.parts.values()) {
            if (tick >= stats.ticks.length) {
                stats.ticks = Arrays.copyOf(stats.ticks, Math.max(1024, tick * 2));
            }
            stats.ticks[tick] = stats.thisTick.sumThenReset();
        }
    }

    /** What has been measured so far, or null if nothing ever was. Call on the server thread. */
    public static Snapshot snapshot() {
        Session now = session;
        if (now == null) {
            return null;
        }
        int ticks = now.ticks;
        Map<Perf.Part, Snapshot.Part> parts = new LinkedHashMap<>();
        now.parts.entrySet().stream()
                .sorted(
                        Map.Entry.comparingByKey(
                                java.util.Comparator.comparing((Perf.Part part) -> part.mod())
                                        .thenComparing(Perf.Part::name)))
                .forEach(entry -> {
                    Stats stats = entry.getValue();
                    long[] work = new long[stats.work.length];
                    Arrays.setAll(work, i -> stats.work[i].sum());
                    parts.put(
                            entry.getKey(),
                            new Snapshot.Part(
                                    entry.getKey().mod(),
                                    entry.getKey().name(),
                                    stats.calls.sum(),
                                    stats.serverNanos.sum(),
                                    stats.otherNanos.sum(),
                                    Arrays.copyOf(stats.ticks, ticks),
                                    stats.bytes.sum(),
                                    work));
                });
        long allocated = 0;
        long[] atEnd = THREADS.getThreadAllocatedBytes(now.threadsAtStart);
        for (int i = 0; i < atEnd.length; i++) {
            // A thread that ended meanwhile reports -1.
            if (atEnd[i] >= 0) {
                allocated += atEnd[i] - now.allocatedAtStart[i];
            }
        }
        Map<String, Long> bytes = new LinkedHashMap<>();
        now.packetBytes.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> bytes.put(entry.getKey(), entry.getValue().sum()));
        return new Snapshot(
                (System.nanoTime() - now.startedAt) / 1e9,
                Arrays.copyOf(now.wall, ticks),
                Arrays.copyOf(now.cpu, ticks),
                ticks == 0 ? 0 : (double) now.playerTicks / ticks,
                allocated,
                now.packets.sum(),
                bytes,
                List.copyOf(parts.values()));
    }
}
