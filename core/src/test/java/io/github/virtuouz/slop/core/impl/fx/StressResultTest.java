package io.github.virtuouz.slop.core.impl.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class StressResultTest {
    @Test
    void refreshLockNeedsRegularFramesAndAKnownRate() {
        long[] mostly60 = {16_600_000, 16_800_000, 16_500_000, 17_000_000, 33_000_000};
        assertTrue(StressResult.nearRefresh(mostly60, 60));
        assertFalse(StressResult.nearRefresh(mostly60, 120));
        assertFalse(StressResult.nearRefresh(mostly60, 0));
        // The average is 60 FPS, but the frames do not stick to refresh.
        assertFalse(StressResult.nearRefresh(new long[] {10_000_000, 23_333_333}, 60));
    }

    @Test
    void ranksAndRatesUseWholeFrames() {
        long[] times = LongStream.rangeClosed(1, 100).map(i -> (101 - i) * 1_000_000).toArray();
        var row = StressResult.measure(times, 25_000_000, 32);
        assertEquals(1000 / 50.5, row.fps());
        assertEquals(50.5, row.mean());
        assertEquals(95, row.p95());
        assertEquals(99, row.p99());
        assertEquals(0.25, row.cpu());
        assertEquals(0.32, row.uploads());
    }

    @Test
    void subtractsEachMetricBeforeJudging() {
        var base = new StressResult(60, 16, 18, 21, 1, 0.5);
        var row = new StressResult(52, 17, 20, 33, 1.25, 1);
        assertEquals(new StressResult(-8, 1, 2, 12, 0.25, 0.5), row.minus(base));
        assertEquals("noticeable", row.minus(base).verdict());
        assertEquals("no difference", base.minus(row).verdict());
    }

    @Test
    void cutoffsIncludeTheBoundaryAndIgnoreAnIsolatedHitch() {
        assertEquals("no difference", new StressResult(0, 1, 1, 100, 0, 0).verdict());
        assertEquals("noticeable", new StressResult(0, 1.7, 0, 0, 0, 0).verdict());
        assertEquals("too much", new StressResult(0, 0, 5.5, 0, 0, 0).verdict());
    }
}
