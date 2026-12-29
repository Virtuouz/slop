package io.github.virtuouz.slop.core.client.fx;

/** What the effects cost, counted since {@link #reset}. For measuring, not for the game. */
public final class FxStats {
    static long drawNanos;
    static long tickNanos;
    static long paintNanos;
    static long heatNanos;
    static long vertices;
    static int pictures;
    static int ticks;
    static int painted;
    static int drawn;
    static int most;

    private FxStats() {}

    public static void reset() {
        drawNanos = tickNanos = paintNanos = heatNanos = vertices = 0;
        pictures = ticks = painted = drawn = most = 0;
    }

    /** One line: time on the render thread for each picture and tick, and what was drawn. */
    public static String report() {
        int p = Math.max(1, pictures), t = Math.max(1, ticks);
        return String.format(
                java.util.Locale.ROOT,
                "effects: %d at most, %.3f ms a picture drawing (of that %.3f ms painting fire),"
                        + " %.3f ms a tick, %d vertices a picture, %.2f fires painted a tick,"
                        + " over %d pictures and %d ticks, %.3f ms a picture computing free fire before upload",
                most,
                drawNanos / 1e6 / p,
                paintNanos / 1e6 / p,
                tickNanos / 1e6 / t,
                vertices / p,
                painted / (float) t,
                pictures,
                ticks,
                heatNanos / 1e6 / p);
    }
}
