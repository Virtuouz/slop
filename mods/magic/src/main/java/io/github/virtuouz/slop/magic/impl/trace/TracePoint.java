package io.github.virtuouz.slop.magic.impl.trace;

/**
 * Where the pen was, and when.
 *
 * @param x to the right, where the sigil's square goes from -1 to 1
 * @param y down
 * @param time in milliseconds since the pen first moved
 */
public record TracePoint(float x, float y, int time) {
    /** Points travel in steps this small, so that both sides judge exactly the same line. */
    public static final float STEPS = 4096;

    /** The place farthest from the middle that can travel. */
    public static final float FARTHEST = Short.MAX_VALUE / STEPS;

    public TracePoint {
        x = Math.round(x * STEPS) / STEPS;
        y = Math.round(y * STEPS) / STEPS;
    }
}
