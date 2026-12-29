package io.github.virtuouz.slop.core.impl.fx;

import java.util.Arrays;
import java.util.Locale;

/** One sample, or its change from the empty scene at the same detail. */
public record StressResult(
        double fps, double mean, double p95, double p99, double cpu, double uploads) {
    // At 60 fps these take about a tenth and a third of a frame. Judge sustained cost,
    // including regularly slow frames, without letting one hitch decide a whole run.
    static final double NOTICEABLE_MS = 1.7;
    static final double TOO_MUCH_MS = 5.5;

    public static StressResult measure(long[] frames, long cpuNanos, long uploaded) {
        Arrays.sort(frames);
        double mean = Arrays.stream(frames).average().orElseThrow() / 1e6;
        return new StressResult(
                1000 / mean,
                mean,
                percentile(frames, 95),
                percentile(frames, 99),
                cpuNanos / 1e6 / frames.length,
                (double) uploaded / frames.length);
    }

    private static double percentile(long[] sorted, int percent) {
        return sorted[(int) Math.ceil(sorted.length * percent / 100.0) - 1] / 1e6;
    }

    /** A driver may still wait for refresh. Allow a little jitter and the odd missed frame. */
    public static boolean nearRefresh(long[] frames, int hz) {
        if (hz <= 0 || frames.length == 0) return false;
        double period = 1e9 / hz;
        int close = 0;
        for (long frame : frames) {
            if (Math.abs(frame - period) <= period * 0.05) close++;
        }
        return close >= 0.8 * frames.length;
    }

    public StressResult minus(StressResult base) {
        return new StressResult(
                fps - base.fps,
                mean - base.mean,
                p95 - base.p95,
                p99 - base.p99,
                cpu - base.cpu,
                uploads - base.uploads);
    }

    public String verdict() {
        double cost = Math.max(mean, p95);
        return cost >= TOO_MUCH_MS
                ? "too much"
                : cost >= NOTICEABLE_MS ? "noticeable" : "no difference";
    }

    public String columns() {
        return String.format(
                Locale.ROOT, "%.2f,%.4f,%.4f,%.4f,%.4f,%.4f", fps, mean, p95, p99, cpu, uploads);
    }
}
