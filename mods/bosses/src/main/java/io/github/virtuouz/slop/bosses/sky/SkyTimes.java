package io.github.virtuouz.slop.bosses.sky;

/**
 * When a break was cracked, broken and closed, in ticks of whatever clock it follows. NaN is not
 * yet. What is seen at a moment follows from these alone, so someone who comes late sees the same.
 */
public record SkyTimes(float crack, float broken, float close, float closeTicks) {
    /** How long the cracks take to grow. */
    public static final int CRACK_TICKS = 30;

    /** How long the pieces are seen falling. */
    public static final int BREAK_TICKS = 200;

    public static final SkyTimes NONE = new SkyTimes(Float.NaN, Float.NaN, Float.NaN, 0);

    public SkyTimes crackedAt(float tick) {
        return new SkyTimes(Float.isNaN(crack) ? tick : crack, broken, close, closeTicks);
    }

    public SkyTimes brokenAt(float tick) {
        // Breaking a whole sky cracks it in the same moment.
        float cracked = Float.isNaN(crack) ? tick - CRACK_TICKS : crack;
        return new SkyTimes(cracked, Float.isNaN(broken) ? tick : broken, close, closeTicks);
    }

    public SkyTimes closedAt(float tick, float ticks) {
        return new SkyTimes(crack, broken, tick, ticks);
    }

    /** Closing has ended: nothing is left to see. */
    public boolean over(float now) {
        return !Float.isNaN(close) && now >= close + Math.max(closeTicks, AT_ONCE_TICKS);
    }

    /** "At once" still fades this short time, so that nothing blinks. */
    public static final int AT_ONCE_TICKS = 8;
}
