package io.github.virtuouz.slop.mobaffixes.mob;

/**
 * How fast to play a walk so that the feet don't slide: the mob's real speed against the speed the
 * animation was made for. One for each mob. The speed is smoothed, as what a client sees jitters.
 */
public final class Pace {
    public static final double SLOWEST = 0.5;
    public static final double FASTEST = 2;
    // So many times the speed it was made for is no walk but a teleport.
    private static final double JUMP = 4;
    // How far it moves towards each new speed in a tick.
    private static final double PER_TICK = 0.15;

    private double speed = -1;
    private double time;

    /**
     * @param measured its speed now, in blocks per second
     * @param madeFor the speed at which the animation's feet don't slide
     * @param now the time in ticks, with the part of the tick that has passed
     */
    public double rate(double measured, double madeFor, double now) {
        if (speed < 0) {
            speed = measured;
        } else if (measured <= madeFor * JUMP) {
            // A jump tells nothing about how fast the legs should go.
            double ticks = Math.clamp(now - time, 0, 10);
            speed += (measured - speed) * (1 - Math.pow(1 - PER_TICK, ticks));
        }
        time = now;
        return Math.clamp(speed / madeFor, SLOWEST, FASTEST);
    }
}
