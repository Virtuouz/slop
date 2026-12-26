package io.github.virtuouz.slop.combat.api;

/**
 * Which movement keys a player holds: one way along the look and one across it.
 *
 * @param along forward, back or none
 * @param across left, right or none
 */
public record Steering(StepWay along, StepWay across) {
    public static final Steering NONE = new Steering(StepWay.NONE, StepWay.NONE);

    /**
     * @param forward above 0 for forward, below 0 for back
     * @param left above 0 for left, below 0 for right
     */
    public static Steering of(double forward, double left) {
        return new Steering(
                forward > 0 ? StepWay.FORWARD : forward < 0 ? StepWay.BACK : StepWay.NONE,
                left > 0 ? StepWay.LEFT : left < 0 ? StepWay.RIGHT : StepWay.NONE);
    }

    /** One number from 0 to 8, to send. */
    public int code() {
        int up = along == StepWay.FORWARD ? 1 : along == StepWay.BACK ? 2 : 0;
        int side = across == StepWay.LEFT ? 1 : across == StepWay.RIGHT ? 2 : 0;
        return up * 3 + side;
    }

    /** The same back. Anything else that is sent counts as no key. */
    public static Steering of(int code) {
        if (code < 0 || code > 8) {
            return NONE;
        }
        int up = code / 3;
        int side = code % 3;
        return of(up == 2 ? -1.0 : up, side == 2 ? -1.0 : side);
    }
}
