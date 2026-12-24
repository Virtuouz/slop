package io.github.virtuouz.slop.mobaffixes.mob;

/**
 * Which moment of a move's animation to show, so that its strike is seen on the tick the server
 * strikes. The animation can't begin until the blend into it is over, so it then hurries until it
 * has caught up. One for each mob, started again with each move. Times are in ticks.
 */
public final class MoveClock {
    // A mob first seen later than this into a move jumps into it.
    private static final double LATE = 4;
    // How much of the animation it has to catch up in, if the strike leaves that much.
    private static final double CATCH_UP = 4;

    private double strike;
    private double behind;
    private double shown;

    /**
     * Whether there is time to blend into a move.
     *
     * @param passed ticks since the move began
     * @param speed at which its animation plays
     * @param strike where in the animation it strikes
     */
    public static boolean blends(double passed, double speed, double strike, int blendTicks) {
        return passed <= LATE && passed * speed + blendTicks < strike;
    }

    /** Begins a move that {@link #blends} or not. */
    public void start(double strike, boolean blended) {
        this.strike = strike;
        // Not known until the blend is over.
        behind = blended ? -1 : 0;
        shown = 0;
    }

    /**
     * The moment to show, asked from when the blend is over.
     *
     * @param due where the animation would be, had it played since the move began
     */
    public double at(double due) {
        if (behind < 0) {
            behind = due;
        }
        double span = Math.min(CATCH_UP, strike - behind);
        double missing = span > 0 ? behind * Math.max(0, 1 - (due - behind) / span) : 0;
        // Never back, though the client's clock is set back now and then.
        shown = Math.max(shown, due - missing);
        return shown;
    }
}
